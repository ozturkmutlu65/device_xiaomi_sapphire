#!/bin/bash
#
# Copyright (C) 2026 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#
# Generates vendor/xiaomi/sapphire without a stock dump. Run it from the root of
# the source tree or from here:
#
#   device/xiaomi/sapphire/setup-vendor.sh [work dir]
#
# With a stock MIUI 14 dump use extract-files.sh instead, see README.md.
#

set -e

MY_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
WORK_DIR="${1:-${HOME}/.cache/sapphire-blobs}"

SAPPHIRE_URL="https://github.com/openscine/vendor_xiaomi_sapphire"
SAPPHIRE_BRANCH="14.0"
TOPAZ_URL="https://github.com/Xiaomi-SD685-Devs/vendor_xiaomi_topaz"
TOPAZ_BRANCH="lineage-20"

fetch() {
    if [ ! -d "${WORK_DIR}/${3}/.git" ]; then
        git clone --depth 1 -b "${2}" "${1}" "${WORK_DIR}/${3}"
    fi
}

mkdir -p "${WORK_DIR}"
fetch "${SAPPHIRE_URL}" "${SAPPHIRE_BRANCH}" sapphire
fetch "${TOPAZ_URL}" "${TOPAZ_BRANCH}" topaz

"${MY_DIR}/extract-files.sh" \
    --system-src "${WORK_DIR}/topaz/proprietary" \
    "${WORK_DIR}/sapphire/proprietary"
