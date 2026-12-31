# CardDroid

Run the HP TouchPad webOS 3.0.5 SDK image locally on ARM64 Android. This app boots the x86 virtual appliance with QEMU. It does not use the ARM tablet recovery image.

[Download the signed APK](https://github.com/xXJSONDeruloXx/CardDroid/releases/latest)

![webOS desktop on Retroid Pocket Duo](docs/home.png)

## Setup

1. Install on a 64-bit ARM Android 9+ device. Allow 1.4 GB free for setup. Landscape works best.
2. Select **Get appliance** to download the 230 MB [webOS Archive TouchPad appliance](https://github.com/webOSArchive/webos-emulator/releases/tag/3.0.5) after confirmation. Alternatively, use **Import local OVA** with that exact file. Only use an image you have permission to run. The APK does not contain webOS.
3. Wait for the Linux boot messages and HP logo to finish. A cold boot can take several minutes. The virtual disk stays in private app storage between launches.

The installer checks the OVA SHA-256 against `8bd51ac2595aa4bc319ac7f5afa3615f821b4ac7d5a4f7c2c38b4dc6cf240e38`. It extracts the two media files, converts the VMDK to a writable raw disk using qemu-img and adjusts the GRUB video mode in the local ISO for SeaVGABIOS at 1024 × 768.

## Controls

Tap the arrow in the bottom-right corner of the dock to launch apps. Use the Android toolbar for Back, Cards, Power and Stop. If the guest locks, press Power to wake it and drag the padlock out of the circle. Give the guest time to respond. A first app launch can take 15–30 seconds.

The SDK uses the original VirtualBox guest driver for absolute coordinates and a PS/2 mouse for button events. [tablet.c](tablet.c) implements the subset of the PCI device used by this guest. [pointer.py](pointer.py) connects QEMU absolute input events to that interface and the PS/2 controller. The USB tablet reserves an input slot so the SDK finds the mouse at event3.

## Hardware test

On a Retroid Pocket Duo running Android 16, the app downloaded and verified the appliance, converted the disk and booted the original SDK to the webOS desktop in about two minutes. After an in-place update, the release APK reopened the existing disk. Touch input opened the launcher and Calculator, entered 7 × 6 = 42, minimized the app with Cards and dismissed it with an upward swipe. Physical keyboard input and the separate local file-picker path remain untested.

| Launcher | Calculator | Card view |
| --- | --- | --- |
| ![Launcher](docs/launcher.png) | ![Calculator](docs/calculator.png) | ![Card view](docs/cards.png) |

## Limits

This is the [archived SDK environment](https://github.com/webOSArchive/webos-emulator), with its original limitations. ARM-only apps, audio, video playback, Bluetooth, camera and multitouch are outside the scope of this port. The guest has no network adapter. Only setup downloads use the Internet. Emulation can use a full CPU core and about 1 GB of RAM. Confirming Stop powers off the virtual machine immediately, so finish pending writes first. Returning to Android's home screen pauses the guest.

## Build

On Ubuntu 24.04 x86-64 (WSL works), install build-essential, gcc-aarch64-linux-gnu, g++-aarch64-linux-gnu, pkg-config, ninja-build, python3-venv, curl, git and qemu-user. From this checkout run

```sh
bash native.sh "$HOME/carddroid-build"
python3 verify.py
python3 verify.py /path/to/webOS.3.0.5.676.Touchpad.ova
```

Choose a fresh work path on a Linux filesystem. The final command is optional and verifies the original media layout and converted disk hash. On Windows use PowerShell 7.4+, a JDK, ANDROID_HOME, Android platform 35 and Build Tools 36.0.0. Run `./build.ps1` to create `out/CardDroid.apk`. Your own update key is created under LocalAppData.

## Credits

[webOS Archive](https://github.com/webOSArchive/webos-emulator) preserved the appliance. [QEMU](https://www.qemu.org/) provides x86 emulation and disk conversion. The APK includes the PC firmware and option ROMs from the pinned QEMU revision. [SeaBIOS](https://www.seabios.org/) supplies the PC and VGA BIOS. The release includes native source packages alongside the tagged Android and build sources. This port uses GPL-2.0-only. Components retain their respective licenses. Unofficial and unaffiliated with HP or LG.
