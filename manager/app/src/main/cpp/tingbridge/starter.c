/* Launch app_process as a detached child, following the Shizuku starter model. */
#include <errno.h>
#include <fcntl.h>
#include <limits.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/poll.h>
#include <unistd.h>

static void child_failed(int fd, const char *stage) {
    int err = errno;
    dprintf(fd, "%s: %s\n", stage, strerror(err));
    _exit(1);
}

int main(int argc, char **argv) {
    const uid_t uid = getuid();
    if ((uid != 0 && uid != 2000) || uid != geteuid()) {
        fputs("TingBridge requires an authorized Root or ADB shell\n", stderr);
        return 1;
    }
    if (argc != 3 || argv[1][0] != '/' || access(argv[1], R_OK) != 0) {
        fputs("Cannot read the installed TingSU APK\n", stderr);
        return 1;
    }
    char classpath[PATH_MAX + 32];
    char process_name[256];
    if (snprintf(classpath, sizeof(classpath), "-Djava.class.path=%s", argv[1]) >= (int) sizeof(classpath)
        || snprintf(process_name, sizeof(process_name), "--nice-name=%s:tingbridge", argv[2]) >= (int) sizeof(process_name)) {
        fputs("TingSU installation path or package name is too long\n", stderr);
        return 1;
    }

    // Detect child setup/exec errors without keeping the ADB or su streams open.
    int status[2];
    if (pipe2(status, O_CLOEXEC) != 0) {
        perror("pipe2");
        return 1;
    }
    const pid_t pid = fork();
    if (pid < 0) {
        perror("fork");
        return 1;
    }
    if (pid == 0) {
        close(status[0]);
        if (setsid() < 0 || chdir("/") != 0) child_failed(status[1], "detach");
        // Shizuku also passes the APK in CLASSPATH when starting app_process.
        if (setenv("CLASSPATH", argv[1], 1) != 0) child_failed(status[1], "set CLASSPATH");
        const int fd = open("/dev/null", O_RDWR | O_CLOEXEC);
        if (fd < 0) child_failed(status[1], "open /dev/null");
        if (dup2(fd, STDIN_FILENO) < 0 || dup2(fd, STDOUT_FILENO) < 0 || dup2(fd, STDERR_FILENO) < 0) {
            child_failed(status[1], "redirect streams");
        }
        if (fd > STDERR_FILENO) close(fd);
        const char *app_process = "/system/bin/app_process";
        execl(app_process, app_process, classpath, "/system/bin", process_name,
              "rikka.shizuku.server.ShizukuService", (char *) NULL);
        child_failed(status[1], "exec app_process");
    }
    close(status[1]);
    struct pollfd ready = { .fd = status[0], .events = POLLIN };
    if (poll(&ready, 1, 4000) <= 0) {
        fputs("TingBridge starter did not complete app_process setup\n", stderr);
        return 1;
    }
    char error[256];
    const ssize_t length = read(status[0], error, sizeof(error));
    if (length != 0) {
        if (length > 0) fwrite(error, 1, (size_t) length, stderr);
        else perror("read app_process status");
        return 1;
    }
    printf("TingBridge: app_process launched (PID %d)\n", pid);
    printf("TINGSU_START_PID=%d\n", pid);
    return 0;
}
