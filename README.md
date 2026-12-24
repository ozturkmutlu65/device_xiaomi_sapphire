# Redmi Note 13 4G (sapphire / sapphiren) - Android 13 (ArrowOS 13.1, LineageOS 20)

| | |
| --- | --- |
| SoC | Qualcomm SM6225-AD, Snapdragon 685 (`bengal`, 5.15 kernel) |
| Shipped with | Android 13, MIUI 14 (`TKQ1.221114.001`) |
| Kernel | Prebuilt GKI 5.15.123 (`android13-5.15`) from V816.0.5.0.UNGMIXM |

## Status

ArrowOS 13.1 builds and boots, tested on sapphiren with HyperOS 2 firmware. LineageOS 20 is not built yet.

Left out for now: Wi-Fi Display, Dolby, tethering offload (IPACM), screen-off UDFPS,
MIUI camera.

## Build ArrowOS 13.1

```bash
mkdir -p ~/arrow && cd ~/arrow
repo init -u https://github.com/ArrowOS-T/android_manifest.git -b arrow-13.1 --git-lfs --depth=1
mkdir -p .repo/local_manifests
curl -o .repo/local_manifests/sapphire.xml \
    https://raw.githubusercontent.com/ozturkmutlu65/device_xiaomi_sapphire/lineage-20/local_manifests/arrow.xml
repo sync -c -j8 --force-sync --no-clone-bundle --no-tags

device/xiaomi/sapphire/apply-patches.sh   # again after every repo sync

source build/envsetup.sh
lunch arrow_sapphire-userdebug            # export ARROW_GAPPS=true first for GApps
m bacon
device/xiaomi/sapphire/check-vendor.sh   # lists what is missing from vendor and odm
```

ArrowOS has no Lineage Health, so charging control is only in the LineageOS build.

## Build LineageOS 20

```bash
mkdir -p ~/los20 && cd ~/los20
repo init -u https://github.com/LineageOS/android.git -b lineage-20.0 --git-lfs --depth=1
mkdir -p .repo/local_manifests
curl -o .repo/local_manifests/sapphire.xml \
    https://raw.githubusercontent.com/ozturkmutlu65/device_xiaomi_sapphire/lineage-20/local_manifests/sapphire.xml
repo sync -c -j8 --force-sync --no-clone-bundle --no-tags

device/xiaomi/sapphire/apply-patches.sh   # again after every repo sync

source build/envsetup.sh
lunch lineage_sapphire-userdebug
mka bacon
```

## Apps

`apps/` holds [Wave](https://github.com/ozturkmutlu65/Wave) (FM radio),
[Rhythm](https://github.com/ozturkmutlu65/Ritim-Music) (music, in place of AOSP Music) and
[FastCharge](https://github.com/ozturkmutlu65/packages_apps_FastCharge/tree/lineage-20) as
prebuilt APKs from their releases: Android 13's Compose and Kotlin are too old to build them
from source. The ROM build signs them. To update one, replace the APK.

## Blobs

| List | Source |
| --- | --- |
| `proprietary-files.txt` | vendor and odm from sapphire, IMS from eqs (Android 13) |
| `proprietary-files-system.txt` | system_ext and product from topaz, Android 13 |

The vendor image of sapphire stayed on Android 13 in HyperOS, so the vendor blobs of
the Android 14 tree work here after `extract-files.sh` undoes their Android 14 fixups.

`vendor/xiaomi/sapphire` is synced ready to use. `setup-vendor.sh` regenerates it from the
public sapphire and topaz blob repositories.

With a stock MIUI 14 dump (V14.0.x.0.TNGMIXM, or TNHMIXM for NFC) that also holds the
IMS blobs:

```bash
device/xiaomi/sapphire/extract-files.sh --system-src <topaz dump> <sapphire dump>
```

## Credits

- openscine, sapphire-sm6225: sapphire Android 14 trees
- Xiaomi-SD685-Devs: topaz lineage-20 tree and the sm6225 HALs
