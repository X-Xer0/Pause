"""Package the shared, readable extension source for Firefox Add-ons."""
from pathlib import Path
import json
import zipfile

root = Path(__file__).resolve().parents[1]
source = root / "chrome"
manifest = json.loads((source / "manifest.json").read_text(encoding="utf-8"))
del manifest["minimum_chrome_version"]
manifest["background"] = {"scripts": ["core.js", "background.js"]}
manifest["browser_specific_settings"] = {
    "gecko": {
        "id": "pause@x-xer0.github.io",
        "strict_min_version": "142.0",
        "data_collection_permissions": {"required": ["none"]},
    }
}
files = [
    "core.js", "background.js", "viewer.js", "landscape.js",
    "popup.html", "popup.css", "popup.js",
    "assets/icons.svg", "assets/manrope.ttf", "assets/Manrope-OFL.txt",
    *manifest["icons"].values(),
]
output = root / "build" / f"Pause-Firefox-{manifest['version']}.zip"
output.parent.mkdir(exist_ok=True)
with zipfile.ZipFile(output, "w") as bundle:
    def add(name, data):
        # Use fixed timestamps and file modes for reproducible archives.
        entry = zipfile.ZipInfo(name)
        entry.create_system = 3
        entry.external_attr = 0o100644 << 16
        bundle.writestr(entry, data, compress_type=zipfile.ZIP_DEFLATED)

    add("manifest.json", json.dumps(manifest, indent=2) + "\n")
    for name in files:
        add(name, (source / name).read_bytes())
print(output)
