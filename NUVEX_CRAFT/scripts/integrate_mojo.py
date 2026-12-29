#!/usr/bin/env python3
"""Patch the checked-out MojoLauncher manifest at build time to expose NUVEX as the app entry screen."""
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parent.parent
manifest = root / "mojo-launcher/app_mojo/src/main/AndroidManifest.xml"
if not manifest.is_file():
    raise SystemExit(f"MojoLauncher manifest missing: {manifest}")
ET.register_namespace("android", "http://schemas.android.com/apk/res/android")
A = "{http://schemas.android.com/apk/res/android}"
tree = ET.parse(manifest)
m = tree.getroot()
app = m.find("application")
if app is None:
    raise SystemExit("MojoLauncher application element missing")

# Preserve TestStorageActivity and every Mojo component; remove only its MAIN/LAUNCHER filter.
test_activity = next((x for x in app.findall("activity") if x.get(A+"name") == ".TestStorageActivity"), None)
if test_activity is None:
    raise SystemExit("MojoLauncher TestStorageActivity missing")
for filt in list(test_activity.findall("intent-filter")):
    actions = [x.get(A+"name") for x in filt.findall("action")]
    cats = [x.get(A+"name") for x in filt.findall("category")]
    if "android.intent.action.MAIN" in actions and "android.intent.category.LAUNCHER" in cats:
        test_activity.remove(filt)

# NUVEX becomes the launcher Activity inside the same APK.
activity_name = "com.nuvex.craft.MainActivity"
nuvex = next((x for x in app.findall("activity") if x.get(A+"name") == activity_name), None)
if nuvex is None:
    nuvex = ET.SubElement(app, "activity", {A+"name": activity_name})
for child in list(nuvex):
    nuvex.remove(child)
for attr, value in {
    A+"exported": "true",
    A+"screenOrientation": "landscape",
    A+"configChanges": "orientation|screenSize|keyboardHidden"
}.items():
    nuvex.set(attr, value)
intent = ET.SubElement(nuvex, "intent-filter")
ET.SubElement(intent, "action", {A+"name": "android.intent.action.MAIN"})
ET.SubElement(intent, "category", {A+"name": "android.intent.category.LAUNCHER"})

# Update the existing resource instead of defining a duplicate string.
strings = manifest.parent / "res/values/strings.xml"
if not strings.is_file():
    raise SystemExit(f"MojoLauncher strings resource missing: {strings}")
strings_tree = ET.parse(strings)
short_name = strings_tree.find(".//string[@name='app_short_name']")
if short_name is None:
    raise SystemExit("MojoLauncher app_short_name resource missing")
short_name.text = "NUVEX CRAFT AI"
strings_tree.write(strings, encoding="utf-8", xml_declaration=True)
tree.write(manifest, encoding="utf-8", xml_declaration=True)
print("Prepared NUVEX launcher entry; retained Mojo storage, installer, runtime, renderer and game components.")
