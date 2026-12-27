---
name: settings
description: Change a setting of the phone or of Infina - Wi-Fi, Bluetooth, battery, brightness, sound, notifications, language, theme, font, text size, wallpaper, default agent. Use when the user wants something on the phone or in Infina set up or changed.
allowed-tools: Bash(infina phone settings:*), Bash(infina theme:*), Bash(infina font:*), Bash(infina wallpaper:*)
---

# Settings

## Infina: change it directly

| Setting | Command |
|---|---|
| Theme | `infina theme list`, `infina theme set NAME`, `infina theme next` |
| Font and text size | `infina font` shows the choices |
| Wallpaper | `infina wallpaper launch` (or jungle, theme, own, system, plain) |
| Default agent | `infina default agent NAME` |
| Tools | `infina tools`, `infina install NAME` |

## The phone: open the right page

Android does not let apps switch these themselves. Run `infina phone settings PAGE` and tell the user which switch to tap.

Pages: wifi, bluetooth, network, airplane, battery, display, sound, storage, notifications, apps, location, security, accessibility, language, date, keyboard, phone.
