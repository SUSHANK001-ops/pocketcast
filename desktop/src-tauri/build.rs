fn main() {
    // Embed an explicit Windows version resource (ProductName, CompanyName, etc.).
    // Accurate metadata lowers antivirus heuristic flags on unsigned builds.
    #[cfg(windows)]
    {
        let mut res = winres::WindowsResource::new();
        res.set_icon("icons/icon.ico");
        res.set("ProductName", "PocketCast Studio");
        res.set("CompanyName", "Sushanka");
        res.set("FileDescription", "PocketCast Studio desktop agent");
        res.set("LegalCopyright", "Copyright (c) 2026 Sushanka");
        res.set("OriginalFilename", "PocketCast Studio.exe");
        res.set("FileVersion", env!("CARGO_PKG_VERSION"));
        res.set("ProductVersion", env!("CARGO_PKG_VERSION"));
        // Non-fatal: if the resource compiler is unavailable, continue the build.
        let _ = res.compile();
    }

    tauri_build::build();
}
