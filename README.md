# Redmi Note 13 4G (sapphire / sapphiren) - Android 14 (crDroid 10)

| | |
| --- | --- |
| SoC | Qualcomm SM6225-AD, Snapdragon 685 (`bengal`, 5.15 kernel) |
| Shipped with | Android 13, MIUI 14 (`TKQ1.221114.001`) |
| Kernel | Prebuilt GKI 5.15.123 (`android13-5.15`) from V816.0.5.0.UNGMIXM, shared with `lineage-20` |

## Status

Work in progress, not built yet. The Android 13 tree is in the `lineage-20` branch.

Left out for now: tethering offload (IPACM), Dolby's AC-3/E-AC-3/AC-4 decoders.

MiuiCamera comes from `device_xiaomi_miuicamera-sapphire` and `vendor_xiaomi_miuicamera-sapphire`
(Git LFS) and replaces the camera of the ROM. Without them the ROM builds with its own camera.

## Build crDroid 10 (Android 14)

```bash
mkdir -p ~/crdroid14 && cd ~/crdroid14
repo init -u https://github.com/crdroidandroid/android.git -b 14.0 --git-lfs --depth=1
mkdir -p .repo/local_manifests
curl -o .repo/local_manifests/sapphire.xml \
    https://raw.githubusercontent.com/ozturkmutlu65/device_xiaomi_sapphire/lineage-21/local_manifests/crdroid.xml
repo sync -c -j8 --force-sync --no-clone-bundle --no-tags

device/xiaomi/sapphire/apply-patches.sh   # again after every repo sync

source build/envsetup.sh
lunch lineage_sapphire-ap2a-userdebug     # export WITH_GAPPS=false first to leave GApps out
m bacon
device/xiaomi/sapphire/check-vendor.sh   # lists what is missing from vendor and odm
```

The Phone and Messages apps are those of Google, they replace the ones of the ROM. They are in
`google/` of the vendor tree and are left out together with the GApps.

GApps are a small set of MindTheGapps. The LFS files of their repository are gone, sync it without
them and take `GmsCore.apk` from the official package, it is the same file:

```bash
GIT_LFS_SKIP_SMUDGE=1 repo sync -c --force-sync --no-clone-bundle --no-tags vendor/gapps
V=MindTheGapps-14.0.0-arm64-20250203_200051
wget -O /tmp/mtg14.zip https://github.com/MindTheGapps/14.0.0-arm64/releases/download/$V/$V.zip
unzip -p /tmp/mtg14.zip system/product/priv-app/GmsCore/GmsCore.apk > \
    vendor/gapps/arm64/proprietary/product/priv-app/GmsCore/GmsCore.apk
```

crDroid 14.0 stopped in May 2025.

## Apps

`apps/` holds [Wave](https://github.com/ozturkmutlu65/Wave) (FM radio),
[Rhythm](https://github.com/ozturkmutlu65/Ritim-Music) (music, in place of AOSP Music) and
[FastCharge](https://github.com/ozturkmutlu65/packages_apps_FastCharge/tree/lineage-20) as
prebuilt APKs from their releases: the Compose and Kotlin of the ROM are too old to build them
from source. The ROM build signs them. To update one, replace the APK.

## Blobs

The same Android 13 blobs as in `lineage-20`, with `extract-files.sh` adapting a few of them:
keymint needs `rkp-V3`, and the ones that use `ALooper` and `AMessage` need
`libstagefright_foundation` of Android 13. The Qualcomm apps and libraries in system_ext and
product come from the Android 14 tree of crDroid, except FM.

## Credits

- crdroidandroid, openscine, sapphire-sm6225: sapphire Android 14 trees
- Xiaomi-SD685-Devs: topaz lineage-20 tree and the sm6225 HALs
