import json
import re
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path
from xml.etree import ElementTree as ET

root = Path(__file__).resolve().parents[1]
source = root / "shared/src/commonMain"
package = source / "kotlin/io/github/benderblog/tianjinradio"
addon = root / "kodi/plugin.video.tianjinradio"
version = ET.parse(addon / "addon.xml").getroot().get("version")
output = root / "build/kodi" / f"{addon.name}-{version}.zip"


def config():
    model = (package / "model/RadioStation.kt").read_text(encoding="utf-8")
    stations = []
    for body in re.findall(r'RadioStation\(\s*("[^)]*)\)', model):
        name, channel, logo = re.findall(r'"([^"]+)"', body)[:3]
        kind = "tv" if "ChannelType.TV" in body else "radio"
        stations.append([kind, channel, name, logo])
    api = (package / "repository/RadioApi.kt").read_text(encoding="utf-8")
    headers = dict(re.findall(r'appendIfNameAbsent\("([^"]+)", "([^"]+)"\)', api))
    values = dict(re.findall(r'val (API|PKG|OUTER_KEY) = "([^"]+)"', api))
    if not headers or len(values) != 3 or {s[0] for s in stations} != {"tv", "radio"}:
        raise ValueError("Check the Kotlin channel and API definitions")
    return dict(values, headers=headers, stations=stations)


def build(deps):
    output.parent.mkdir(exist_ok=True, parents=True)
    with zipfile.ZipFile(output, "w", zipfile.ZIP_DEFLATED) as archive:
        for path in [*addon.glob("*.py"), addon / "addon.xml"]:
            archive.write(path, f"{addon.name}/{path.name}")
        archive.writestr(f"{addon.name}/config.json", json.dumps(config(), ensure_ascii=False))
        archive.write(source / "composeResources/drawable/radio_dango.png", f"{addon.name}/icon.png")
        for path in deps.rglob("*"):
            if path.is_file() and (path.suffix == ".py" or path.name.startswith("LICENSE")):
                archive.write(path, f"{addon.name}/lib/{path.relative_to(deps)}")
    print(output)


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run([sys.executable, "-m", "pip", "install", "--no-compile",
                        "--target", tmp, "pyDes==2.0.1", "rsa==4.9.1", "pyasn1==0.6.3"], check=True)
        build(Path(tmp))
