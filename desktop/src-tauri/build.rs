fn main() {
    // Embeds the Windows version resource (ProductName, CompanyName, etc.)
    // from tauri.conf.json bundle metadata + the committed .rc via tauri-build.
    tauri_build::build();
}
