# Redmi Note 13 4G (sapphire / sapphiren) - Android 13 (ArrowOS 13.1, Bootleggers 7.1, crDroid 9, LineageOS 20)

| | |
| --- | --- |
| SoC | Qualcomm SM6225-AD, Snapdragon 685 (`bengal`, 5.15 kernel) |
| Shipped with | Android 13, MIUI 14 (`TKQ1.221114.001`) |
| Kernel | Prebuilt GKI 5.15.123 (`android13-5.15`) from V816.0.5.0.UNGMIXM |

## Status

ArrowOS 13.1 builds and boots, tested on sapphiren with HyperOS 2 firmware. Bootleggers 7.1,
crDroid 9.20 and LineageOS 20 are not built yet.

Left out for now: Dolby's AC-3/E-AC-3/AC-4 decoders, tethering offload (IPACM).

MiuiCamera comes from `device_xiaomi_miuicamera-sapphire` and
`vendor_xiaomi_miuicamera-sapphire` (Git LFS) and replaces the camera of the ROM. Without them
the ROM builds with its own camera. It isn't tested on Android 13 yet.

Screen-off fingerprint is reported by `sensors/` and is off by default. On ArrowOS the switch is
in the screen lock settings.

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

ArrowOS has no Lineage Health, so charging control is only in the crDroid and LineageOS builds.

## Build Bootleggers 7.1

```bash
mkdir -p ~/bootleg && cd ~/bootleg
repo init -u https://github.com/BootleggersROM/manifest.git -b tirimbino --git-lfs --depth=1
git clone -b lineage-20 https://github.com/ozturkmutlu65/local_manifests_sapphire .repo/local_manifests
repo sync -c -j8 --force-sync --no-clone-bundle --no-tags

device/xiaomi/sapphire/apply-patches.sh   # again after every repo sync

source build/envsetup.sh
lunch bootleg_sapphire-userdebug          # export WITH_GAPPS=true first for GApps
m bacon
```

Use the BootleggersROM manifest: the Bootleggers-BrokenLab one lost its `frameworks/base`.
The same manifest is in `local_manifests/bootleg.xml`.

## Build crDroid 9.20 (Android 13)

```bash
mkdir -p ~/crdroid && cd ~/crdroid
repo init -u https://github.com/crdroidandroid/android.git -b 13.0 --git-lfs --depth=1
mkdir -p .repo/local_manifests
curl -o .repo/local_manifests/sapphire.xml \
    https://raw.githubusercontent.com/ozturkmutlu65/device_xiaomi_sapphire/lineage-20/local_manifests/crdroid.xml
repo sync -c -j8 --force-sync --no-clone-bundle --no-tags

device/xiaomi/sapphire/apply-patches.sh   # again after every repo sync

source build/envsetup.sh
lunch lineage_sapphire-userdebug          # export WITH_GAPPS=false first to leave GApps out
m bacon
device/xiaomi/sapphire/check-vendor.sh   # lists what is missing from vendor and odm
```

GApps are a small set of MindTheGapps. crDroid 13.0 stopped at the September 2024 security
patch.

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
