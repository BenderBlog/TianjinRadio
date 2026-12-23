from datetime import datetime, timedelta
from pathlib import Path

import xbmc
import xbmcaddon
import xbmcvfs

from guide import ZONE, playlist, refresh


def warn(message):
    xbmc.log(f"[TianjinRadio] {message}", xbmc.LOGWARNING)


folder = Path(xbmcvfs.translatePath(xbmcaddon.Addon().getAddonInfo("profile")))
monitor = xbmc.Monitor()
playlist(folder)
while not monitor.abortRequested():
    try:
        refresh(folder, monitor.abortRequested, warn)
    except Exception as error:
        warn(f"Guide update failed: {type(error).__name__}")
    now = datetime.now(ZONE)
    midnight = (now + timedelta(days=1)).replace(hour=0, minute=0, second=0, microsecond=0)
    if monitor.waitForAbort(min(6 * 3600, (midnight - now).total_seconds() + 10)):
        break
