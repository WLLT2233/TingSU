use std::{env, fs::File, io::{self, Write}};

fn main() -> io::Result<()> {
    let mut encoder = libflate::deflate::Encoder::new(io::stdout().lock());
    let path = env::args_os().nth(1).ok_or(io::ErrorKind::InvalidInput)?;
    io::copy(&mut File::open(path)?, &mut encoder)?;
    encoder.finish().into_result()?.flush()
}
