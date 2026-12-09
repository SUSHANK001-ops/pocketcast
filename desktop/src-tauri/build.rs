fn main() {
    // Tauri embeds the Windows version resource (ProductName, CompanyName, icon,
    // FileVersion, LegalCopyright) from tauri.conf.json's bundle metadata. We let
    // it own the VERSION resource to avoid a duplicate-resource link error.
    tauri_build::build();
}
