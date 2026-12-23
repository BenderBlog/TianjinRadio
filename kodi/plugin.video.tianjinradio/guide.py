from datetime import datetime, timedelta, timezone
from xml.etree import ElementTree as ET

from tianjin import STATIONS, programs

ZONE = timezone(timedelta(hours=8))
GROUPS = {"tv": "天津电视", "radio": "天津广播"}


def link(channel):
    return f"plugin://plugin.video.tianjinradio/?play={channel}"


def playlist(folder):
    folder.mkdir(parents=True, exist_ok=True)
    lines = ["#EXTM3U"]
    for kind, channel, name, logo in STATIONS:
        radio = "true" if kind == "radio" else "false"
        lines.append(f'#EXTINF:-1 tvg-id="{channel}" tvg-logo="{logo}" '
                     f'group-title="{GROUPS[kind]}" radio="{radio}",{name}')
        lines.append(link(channel))
    tmp = folder / "channels.tmp"
    tmp.write_text("\n".join(lines) + "\n", encoding="utf-8")
    tmp.replace(folder / "channels.m3u")


def timestamp(value):
    return datetime.fromisoformat(value).strftime("%Y%m%d%H%M%S +0800")


def refresh(folder, cancelled, log):
    target = folder / "guide.xml"
    today = datetime.now(ZONE).date()
    days = [today, today + timedelta(days=1)]
    root = ET.Element("tv")
    for _, channel, name, logo in STATIONS:
        node = ET.SubElement(root, "channel", id=channel)
        ET.SubElement(node, "display-name").text = name
        ET.SubElement(node, "icon", src=logo)

    entries = {}
    if target.exists():
        try:
            for node in ET.parse(target).iter("programme"):
                if node.get("stop", "") >= today.strftime("%Y%m%d"):
                    entries[node.get("channel"), node.get("start")] = node
        except ET.ParseError:
            log("Invalid cached guide")
    for kind, channel, name, _ in STATIONS:
        for day in days:
            if cancelled():
                return
            try:
                items = list(programs(kind, channel, day))
            except (OSError, ValueError, KeyError, TypeError) as error:
                log(f"{name} {day} {type(error).__name__}")
                continue
            for item in items:
                try:
                    start = timestamp(item["startTime"])
                    stop = timestamp(item["endTime"])
                    title = item["text"].strip()
                except (KeyError, ValueError, TypeError, AttributeError):
                    continue
                if title and start < stop:
                    node = ET.Element("programme", channel=channel, start=start, stop=stop)
                    ET.SubElement(node, "title", lang="zh").text = title
                    entries[channel, start] = node
    root.extend(entries.values())
    tmp = folder / "guide.tmp"
    ET.ElementTree(root).write(tmp, encoding="utf-8", xml_declaration=True)
    tmp.replace(target)
