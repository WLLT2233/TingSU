"""Apply upstream source changes to the vendored payloads in a build checkout."""

import argparse
from dataclasses import dataclass
import json
import os
from pathlib import Path
import re
import subprocess
from tempfile import TemporaryDirectory
from zipfile import ZIP_DEFLATED, ZipFile


@dataclass(frozen=True)
class Source:
    path: str
    repo: str
    base: str
    omitted: tuple[str, ...] = ()


class MergeConflict(Exception):
    def __init__(self, source, revision, paths):
        super().__init__(f"{source.repo} {source.base} -> {revision}")
        self.source = source
        self.revision = revision
        self.paths = paths


NATIVE_DEPS = "external/NyaZygisk/loader/src/external"
PAYLOADS = {
    "sui": (
        Source(
            "userspace/sui", "XiaoTong6666/Sui", "d550a7b7e0e3fc72cd7e53652112c8cfeeb399f3",
            ("README.md", "README.ja.md", "README.zh-CN.md"),
        ),
        Source("userspace/sui/api", "XiaoTong6666/Shizuku-API", "67ee5b8ac2bd128a2d7e48a1c5576d10e1a16fca"),
    ),
    "nyazygisk": (
        Source("external/NyaZygisk", "HSSkyBoy/NyaZygisk", "d09fb454adcfc6edec5925269862c54b3d15da22"),
        Source(f"{NATIVE_DEPS}/lsplt", "JingMatrix/LSPlt", "a89012ef2d1dbc62b6fc205cb941f00a9c9a3d18"),
        Source(f"{NATIVE_DEPS}/dobby", "LSPosed/Dobby", "c1da0315d7a2069bde2ab432e45d4ab6df91237a"),
        Source(f"{NATIVE_DEPS}/rv64hook", "eirv/riscv64-inline-hook", "aabeea02d25a299eb942e4f2dbe5f885ac505cce"),
        Source(f"{NATIVE_DEPS}/bhook", "HSSkyBoy/bhook", "4e0559b13a150eb3c63e4d19ad39aadc2e708e80"),
        Source(f"{NATIVE_DEPS}/yukiplt", "Rouyashiki/YukiPLT", "94dca61f3c8ae5ec69e663d427104e3647191371"),
    ),
}


def git(directory, *args, input=None, env=None):
    return subprocess.run(
        ["git", *args], cwd=directory, input=input, stdout=subprocess.PIPE,
        env=env, check=True,
    ).stdout


def fetch(directory, url, revision, env):
    directory.mkdir()
    git(directory, "init", "--quiet")
    git(directory, "fetch", "--quiet", "--no-auto-maintenance", "--depth=1", "--no-tags", url, revision, env=env)
    return git(directory, "rev-parse", "FETCH_HEAD^{commit}", env=env).decode("ascii").strip()


def submodules(directory, revision, env):
    links = {}
    for entry in git(directory, "ls-tree", "-rz", revision, env=env).split(b"\0"):
        if entry.startswith(b"160000 commit "):
            info, path = entry.split(b"\t", 1)
            links[path.decode()] = info.split()[2].decode("ascii")
    return links


def apply_update(root, directory, source, revision, allowed_submodules, env):
    # TingSU maintains its own Sui documentation in UPSTREAM.md.
    omitted = (".gitmodules", *source.omitted)
    patch = git(
        directory, "diff", "--binary", "--full-index", "--no-ext-diff",
        "--ignore-submodules=all", source.base, revision, "--", ".",
        *(f":(top,exclude,literal){path}" for path in omitted), env=env,
    )
    links = submodules(directory, revision, env)
    if allowed_submodules is None:
        base_links = submodules(directory, source.base, env)
        changed_links = {path for path in base_links.keys() | links.keys() if base_links.get(path) != links.get(path)}
    else:
        changed_links = allowed_submodules ^ links.keys()
    if changed_links:
        raise MergeConflict(source, revision, [f"{source.path}/{path}" for path in sorted(changed_links)])
    if patch:
        try:
            git(root, "apply", "--3way", f"--directory={source.path}", "-", input=patch)
        except subprocess.CalledProcessError as error:
            if error.returncode != 1:
                raise
            paths = git(root, "diff", "--name-only", "--diff-filter=U", "--", source.path).decode().splitlines()
            raise MergeConflict(source, revision, paths or [source.path]) from error
    return links


def update_sui_version(root, revisions):
    revision, api_revision = (source["revision"] for source in revisions)
    module = git(root, "show", f"{revision}:module.gradle.kts").decode("utf-8")
    manifest = git(root, "show", f"{api_revision}:manifest.gradle.kts").decode("utf-8")
    major = re.search(r'^extra\["api_version_major"\]\s*=\s*(\d+)\s*$', manifest, re.MULTILINE)
    minor = re.search(r"^val moduleVersionMinor\s*=\s*(\d+)\s*$", module, re.MULTILINE)
    patch = re.search(r'^val moduleVersionPatch\s*=\s*"(\d+(?:\.\d+)*)"\s*$', module, re.MULTILINE)
    if not (major and minor and patch):
        raise ValueError(f"Review Sui {revision} version metadata")

    version = ".".join(field[1] for field in (major, minor, patch))
    # Preserve TingSU's existing Android version code scheme (13.5.4 -> 130504).
    version_code = int(major[1]) * 10000 + int(minor[1]) * 100 + int(patch[1].split(".")[0])
    version_file = root / revisions[0]["path"] / "payload-version.txt"
    version_file.write_text(
        "# Version of the Sui source embedded by TingSU.\n"
        f"version={version}\nversion_code={version_code}\nupstream_commit={revision}\n",
        encoding="utf-8", newline="\n",
    )


def sync(root, sources):
    project, *dependencies = sources
    if git(root, "status", "--porcelain", "--", project.path):
        raise ValueError(f"Start with a clean checkout of {project.path}")
    # Keep fetched blobs available for git apply and conflict resolution. The
    # temporary repositories hold the upstream refs and shallow boundaries.
    objects = git(root, "rev-parse", "--path-format=absolute", "--git-path", "objects").decode().strip()
    env = dict(os.environ, GIT_OBJECT_DIRECTORY=objects)
    child_paths = {dep.path.removeprefix(f"{project.path}/") for dep in dependencies}
    revisions = []
    links = {}
    for number, source in enumerate(sources):
        upstream = f"https://github.com/{source.repo}.git"
        with TemporaryDirectory() as temporary:
            directory = Path(temporary) / "upstream"
            ref = "refs/heads/main" if number == 0 else links[source.path.removeprefix(f"{project.path}/")]
            revision = fetch(directory, upstream, ref, env)
            if revision != source.base:
                # Fetch the base in a separate repo. Git diff uses the shared
                # objects, while each fetch writes its own shallow boundaries.
                fetch(Path(temporary) / "base", upstream, source.base, env)
            print(f"{source.repo} {source.base} -> {revision}", flush=True)
            new_links = apply_update(root, directory, source, revision, child_paths if number == 0 else None, env)
            if number == 0:
                links = new_links
        revisions.append({"repo": source.repo, "path": source.path, "base": source.base, "revision": revision})

    if project == PAYLOADS["sui"][0]:
        update_sui_version(root, revisions)

    return revisions


def package_sources(root, sources, output):
    project = sources[0]
    local_revision = git(root, "rev-parse", "HEAD").decode("ascii").strip()
    manifest = {"tingsu": local_revision, "mode": "latest"}
    try:
        revisions = sync(root, sources)
        patch = git(root, "diff", "--binary", "--full-index", "--no-ext-diff", "HEAD", "--", project.path)
    except MergeConflict as error:
        git(root, "restore", "--source=HEAD", "--staged", "--worktree", "--", project.path)
        if git(root, "status", "--porcelain", "--", project.path):
            raise ValueError(f"Could not restore vendored source in {project.path}") from error
        print(f"Upstream merge conflict in {error}. Building the vendored source.", flush=True)
        for path in error.paths:
            print(f"  {path}", flush=True)
        manifest.update(mode="vendored", conflict={
            "repo": error.source.repo, "revision": error.revision, "paths": error.paths,
        })
        summary = os.environ.get("GITHUB_STEP_SUMMARY")
        if summary:
            with Path(summary).open("a", encoding="utf-8") as stream:
                stream.write(f"### {project.repo}\n\n")
                stream.write("合并冲突，使用仓库内版本。Merge conflict, building vendored sources.\n\n")
                stream.write(f"- {error.source.repo} `{error.revision}`\n")
                stream.writelines(f"- `{path}`\n" for path in error.paths)
        revisions = [
            {"repo": source.repo, "path": source.path, "base": source.base, "revision": source.base}
            for source in sources
        ]
        patch = b""

    manifest["sources"] = revisions
    output.parent.mkdir(parents=True, exist_ok=True)
    with ZipFile(output, "w", compression=ZIP_DEFLATED) as archive:
        archive.writestr("revisions.json", json.dumps(manifest, indent=2) + "\n")
        archive.writestr("vendor.patch", patch)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("payload", choices=PAYLOADS)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    try:
        package_sources(Path(__file__).resolve().parents[1], PAYLOADS[args.payload], args.output)
    except (OSError, ValueError, subprocess.CalledProcessError) as error:
        parser.exit(1, f"{error}\n")


if __name__ == "__main__":
    main()
