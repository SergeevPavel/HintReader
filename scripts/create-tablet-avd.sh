#!/usr/bin/env bash
# Creates the baseline emulator: 10" tablet (2560x1600 @ 320dpi), portrait, API 37.
# Written by hand because the SDK command-line tools (avdmanager) are not required.
set -euo pipefail

SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
AVD_NAME="${AVD_NAME:-HintReader_Tablet_10}"
IMAGE="${IMAGE:-system-images/android-37.0/google_apis_playstore/x86_64/}"
AVD_HOME="${ANDROID_AVD_HOME:-$HOME/.android/avd}"
AVD_DIR="$AVD_HOME/$AVD_NAME.avd"

if [[ ! -d "$SDK/$IMAGE" ]]; then
  echo "System image not found: $SDK/$IMAGE (install it via Android Studio > SDK Manager)" >&2
  exit 1
fi
if [[ -d "$AVD_DIR" ]]; then
  echo "AVD '$AVD_NAME' already exists at $AVD_DIR"
  exit 0
fi

ABI=$(basename "$IMAGE")
mkdir -p "$AVD_DIR"
cat > "$AVD_HOME/$AVD_NAME.ini" <<INI
avd.ini.encoding=UTF-8
path=$AVD_DIR
path.rel=avd/$AVD_NAME.avd
target=android-37.0
INI

cat > "$AVD_DIR/config.ini" <<INI
AvdId=$AVD_NAME
avd.ini.displayname=HintReader Tablet 10in API 37
avd.ini.encoding=UTF-8
PlayStore.enabled=true
abi.type=$ABI
hw.cpu.arch=$ABI
hw.cpu.ncore=4
hw.ramSize=4096
vm.heapSize=512
disk.dataPartition.size=8G
hw.device.manufacturer=Generic
hw.device.name=medium_tablet
hw.lcd.width=1600
hw.lcd.height=2560
hw.lcd.density=320
hw.initialOrientation=portrait
hw.keyboard=yes
hw.mainKeys=no
hw.gpu.enabled=yes
hw.gpu.mode=auto
hw.accelerometer=yes
hw.sensors.orientation=yes
hw.sdCard=yes
sdcard.size=512M
showDeviceFrame=no
skin.dynamic=yes
skin.name=1600x2560
skin.path=_no_skin
image.sysdir.1=$IMAGE
tag.id=google_apis_playstore
tag.display=Google Play
fastboot.forceColdBoot=no
INI

echo "Created AVD '$AVD_NAME'. Start it with: $SDK/emulator/emulator -avd $AVD_NAME"
