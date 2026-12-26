#!/bin/bash
#
# Copyright (C) 2026 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#
# Applies patches/<project>/*.patch. Run it again after every repo sync, patches
# that are already applied are skipped.
#

set -e

MY_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ANDROID_ROOT="$(cd "${MY_DIR}/../../.." && pwd)"

cd "${MY_DIR}/patches"
find . -name "*.patch" | sort | while read -r patch; do
    patch="${patch#./}"
    project="${patch%/*}"
    file="${MY_DIR}/patches/${patch}"
    if [ ! -d "${ANDROID_ROOT}/${project}" ]; then
        # only one of vendor/{arrow,bootleggers,lineage} exists
        echo "-- ${project}: not in this tree, skipped"
        continue
    fi
    if [[ "${patch}" == *.arrow.patch && ! -d "${ANDROID_ROOT}/vendor/arrow" ]]; then
        echo "-- ${project}: only for ArrowOS, skipped"
        continue
    fi
    if [[ "${patch}" == *.crdroid.patch && ! -f "${ANDROID_ROOT}/vendor/lineage/config/crdroid.mk" ]]; then
        echo "-- ${project}: only for crDroid, skipped"
        continue
    fi
    cd "${ANDROID_ROOT}/${project}"
    if git apply --reverse --check "${file}" 2> /dev/null; then
        echo "-- ${project}: already applied"
    else
        git apply --check "${file}"
        git apply "${file}"
        echo "++ ${project}: applied ${patch##*/}"
    fi
done
