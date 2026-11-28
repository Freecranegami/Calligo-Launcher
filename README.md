# Calligo Launcher

<p align="center">
  <img width="220" alt="Calligo Launcher logo" src="/image/calligo_logo.svg"/>
</p>

<p align="center"><b>A lightweight, modern FOSS Android launcher based on AOSP's Launcher3.</b></p>

## About

Calligo Launcher is a fork of [Murine Launcher](https://github.com/alesimula/Murine-launcher), which is itself built on AOSP's Launcher3 (using [yuchuangu85's repo](https://github.com/yuchuangu85/Launcher3) as a base).

It aims for a minimalistic, clean look and feel with essential customization options and no bloat.

## Compatibility

- Android 8 and above.
- Blur effects need Android 12 or above. Some OEM ROMs hide or disable window-level blurs; if that happens, look for an "Allow window-level blurs" option in Display Options or Developer Options, or try [this Magisk module](https://github.com/Magisk-Modules-Alt-Repo/enable-blurs) on rooted devices.

## Building

Last tested on:

- Android Studio: Quail 4 (2026.1.4)
- Gradle: 9.7.1 (bundled)

Clone the repo, open it in Android Studio, let Gradle sync, then build the `aospWithQuickstep` variant.

## Contributing

Issues and pull requests are welcome at [Freecranegami/Calligo-Launcher](https://github.com/Freecranegami/Calligo-Launcher).

## License

Licensed under the Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).

## Credits

- [Murine Launcher](https://github.com/alesimula/Murine-launcher) by Alex Sim (alesimula), the project this is forked from
- [Launcher3](https://android.googlesource.com/platform/packages/apps/Launcher3/) from the Android Open Source Project
- [yuchuangu85's Launcher3 repo](https://github.com/yuchuangu85/Launcher3)
- [Preview art by Miikrowelle](https://miikrowelle.straw.page)
- [Some icons from Lets Icons by sadik sajid](https://www.figma.com/community/plugin/1551156216287797438)
