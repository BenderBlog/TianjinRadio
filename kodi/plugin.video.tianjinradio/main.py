import sys
from urllib.parse import parse_qs

import xbmc
import xbmcaddon
import xbmcgui
import xbmcplugin
import xbmcvfs

from guide import GROUPS, link
from tianjin import STATIONS, play_url

handle = int(sys.argv[1])
params = parse_qs(sys.argv[2].lstrip("?"))


def resolve(channel):
    item = xbmcgui.ListItem()
    try:
        station = next(s for s in STATIONS if s[1] == channel)
        item.setLabel(station[2])
        item.setArt({"thumb": station[3]})
        item.setPath(play_url(channel))
        item.setContentLookup(False)
        item.setMimeType("application/vnd.apple.mpegurl")
        item.setProperty("IsLive", "true")
    except Exception as error:
        xbmc.log(f"[TianjinRadio] Playback failed: {type(error).__name__}", xbmc.LOGERROR)
        xbmcplugin.setResolvedUrl(handle, False, item)
        return
    xbmcplugin.setResolvedUrl(handle, True, item)


def browse(kind):
    if not kind:
        for key, label in GROUPS.items():
            xbmcplugin.addDirectoryItem(handle, sys.argv[0] + "?kind=" + key,
                                        xbmcgui.ListItem(label=label), True)
        xbmcplugin.addDirectoryItem(handle, sys.argv[0] + "?paths=1",
                                    xbmcgui.ListItem(label="查看 IPTV Simple 文件位置"), False)
    else:
        for group, channel, name, logo in STATIONS:
            if group == kind:
                item = xbmcgui.ListItem(label=name)
                item.setArt({"thumb": logo, "icon": logo})
                item.setProperty("IsPlayable", "true")
                xbmcplugin.addDirectoryItem(handle, link(channel), item, False)
    xbmcplugin.endOfDirectory(handle)


if "play" in params:
    resolve(params["play"][0])
elif "paths" in params:
    folder = xbmcvfs.translatePath(xbmcaddon.Addon().getAddonInfo("profile"))
    xbmcgui.Dialog().textviewer("IPTV Simple 本地文件", f"{folder}\n\n频道列表  channels.m3u\n节目单  guide.xml")
    xbmcplugin.endOfDirectory(handle, succeeded=False)
else:
    browse(params.get("kind", [None])[0])
