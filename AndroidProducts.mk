#
# Copyright (C) 2023 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#

ifneq ($(wildcard vendor/arrow/config/common.mk),)
PRODUCT_MAKEFILES := \
    $(LOCAL_DIR)/arrow_sapphire.mk

COMMON_LUNCH_CHOICES := \
    arrow_sapphire-user \
    arrow_sapphire-userdebug \
    arrow_sapphire-eng
else ifneq ($(wildcard vendor/bootleggers/config/common.mk),)
PRODUCT_MAKEFILES := \
    $(LOCAL_DIR)/bootleg_sapphire.mk

COMMON_LUNCH_CHOICES := \
    bootleg_sapphire-user \
    bootleg_sapphire-userdebug \
    bootleg_sapphire-eng
else
PRODUCT_MAKEFILES := \
    $(LOCAL_DIR)/lineage_sapphire.mk

COMMON_LUNCH_CHOICES := \
    lineage_sapphire-user \
    lineage_sapphire-userdebug \
    lineage_sapphire-eng
endif
