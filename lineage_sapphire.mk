#
# Copyright (C) 2024 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#

# Inherit from those products. Most specific first.
$(call inherit-product, $(SRC_TARGET_DIR)/product/core_64_bit.mk)
$(call inherit-product, $(SRC_TARGET_DIR)/product/full_base_telephony.mk)

# Inherit from sapphire device
$(call inherit-product, device/xiaomi/sapphire/device.mk)

# device.mk names packages that not every ROM has, check-vendor.sh lists what is missing
TARGET_DISABLE_EPPE := true

# Inherit some common Lineage stuff.
$(call inherit-product, vendor/lineage/config/common_full_phone.mk)

# GApps, a small set of MindTheGapps: no Google app, TalkBack and Markup, the Play Store has
# them, and no Google setup wizard, it crashes once Wi-Fi is connected and the ROM has its own.
# Built in when vendor/gapps is there, export WITH_GAPPS=false to leave them out
ifneq ($(wildcard vendor/gapps/arm64/arm64-vendor.mk),)
WITH_GAPPS ?= true
endif
ifeq ($(WITH_GAPPS),true)
TARGET_IS_GROUPER := true
$(call inherit-product, vendor/gapps/arm64/arm64-vendor.mk)
PRODUCT_PACKAGES += \
    SpeechServicesByGoogle

# Phone and Messages of Google in place of those of the ROM
$(call inherit-product-if-exists, vendor/xiaomi/sapphire/google/google-vendor.mk)
endif

PRODUCT_NAME := lineage_sapphire
PRODUCT_DEVICE := sapphire
PRODUCT_MANUFACTURER := Xiaomi
PRODUCT_BRAND := Redmi
PRODUCT_MODEL := Redmi Note 13

PRODUCT_GMS_CLIENTID_BASE := android-xiaomi

# Boot animation
TARGET_BOOT_ANIMATION_RES := 1080

# Fingerprint
PRODUCT_BUILD_PROP_OVERRIDES += \
    PRIVATE_BUILD_DESC="sapphire_global-user 13 TKQ1.221114.001 V14.0.10.0.TNGMIXM release-keys"

BUILD_FINGERPRINT := Redmi/sapphire_global/sapphire:13/TKQ1.221114.001/V14.0.10.0.TNGMIXM:user/release-keys
