/*
 * Copyright (C) 2020 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

#include <aidl/android/hardware/power/BnPower.h>
#include <android-base/file.h>
#include <android-base/logging.h>
#include <fcntl.h>
#include <linux/input.h>
#include <sys/ioctl.h>
#include <unistd.h>

#include <atomic>
#include <chrono>
#include <thread>

#include "../udfps/xiaomi_touch.h"

#define TOUCH_DEV_PATH "/dev/xiaomi-touch"
#define TOUCH_MAGIC 'T'

/* Ids from thermal-map.conf */
#define THERMAL_PROFILE_PATH "/sys/class/thermal/thermal_message/sconfig"
#define THERMAL_PROFILE_NORMAL "0"
#define THERMAL_PROFILE_GAME "20"

namespace {
int open_ts_input() {
    int fd = -1;
    DIR *dir = opendir("/dev/input");

    if (dir != NULL) {
        struct dirent *ent;

        while ((ent = readdir(dir)) != NULL) {
            if (ent->d_type == DT_CHR) {
                char absolute_path[PATH_MAX] = {0};
                char name[80] = {0};

                strcpy(absolute_path, "/dev/input/");
                strcat(absolute_path, ent->d_name);

                fd = open(absolute_path, O_RDWR);
                if (ioctl(fd, EVIOCGNAME(sizeof(name) - 1), &name) > 0) {
                    if (strcmp(name, "fts") == 0 || strcmp(name, "goodix_ts") == 0 ||
                            strcmp(name, "NVTCapacitiveTouchScreen") == 0)
                        break;
                }

                close(fd);
                fd = -1;
            }
        }

        closedir(dir);
    }

    return fd;
}

std::atomic<int> game_generation{0};

void touch_ioctl(int fd, int cmd, int mode, int value) {
    int buf[MAX_BUF_SIZE] = {0 /* primary display */, mode, value};
    if (ioctl(fd, _IO(TOUCH_MAGIC, cmd), &buf) < 0) {
        PLOG(WARNING) << "Touch command " << cmd << " failed for mode " << mode;
    }
}

/*
 * The touch driver only sends these settings to the controller while Touch_Game_Mode is set, so it
 * has to come first. Resetting it puts all of them back to the driver defaults.
 */
void set_touch_game_mode(bool enabled) {
    int fd = open(TOUCH_DEV_PATH, O_RDWR | O_CLOEXEC);
    if (fd < 0) {
        PLOG(WARNING) << "Failed to open " << TOUCH_DEV_PATH;
        return;
    }

    if (enabled) {
        touch_ioctl(fd, SET_CUR_VALUE, Touch_Game_Mode, 1);
        touch_ioctl(fd, SET_CUR_VALUE, Touch_Active_MODE, 1);
        touch_ioctl(fd, SET_CUR_VALUE, Touch_UP_THRESHOLD, 2);
        touch_ioctl(fd, SET_CUR_VALUE, Touch_Tolerance, 2);
        touch_ioctl(fd, SET_CUR_VALUE, Touch_Edge_Filter, 0);
    } else {
        touch_ioctl(fd, RESET_MODE, Touch_Game_Mode, 0);
    }

    close(fd);
}

void on_game_mode_changed(bool enabled) {
    const int generation = ++game_generation;

    set_touch_game_mode(enabled);

    if (!android::base::WriteStringToFile(enabled ? THERMAL_PROFILE_GAME : THERMAL_PROFILE_NORMAL,
                                          THERMAL_PROFILE_PATH)) {
        PLOG(WARNING) << "Failed to write " << THERMAL_PROFILE_PATH;
    }

    // When the screen turns on into a game, the controller may still be resuming. Apply it again.
    if (enabled) {
        std::thread([generation]() {
            std::this_thread::sleep_for(std::chrono::seconds(1));
            if (generation == game_generation) {
                set_touch_game_mode(true);
            }
        }).detach();
    }
}
}  // anonymous namespace

namespace aidl {
namespace android {
namespace hardware {
namespace power {
namespace impl {

static constexpr int kInputEventWakeupModeOff = 4;
static constexpr int kInputEventWakeupModeOn = 5;

using ::aidl::android::hardware::power::Mode;

bool isDeviceSpecificModeSupported(Mode type, bool* _aidl_return) {
    switch (type) {
        case Mode::DOUBLE_TAP_TO_WAKE:
        case Mode::GAME:
            *_aidl_return = true;
            return true;
        default:
            return false;
    }
}

bool setDeviceSpecificMode(Mode type, bool enabled) {
    switch (type) {
        case Mode::DOUBLE_TAP_TO_WAKE: {
            int fd = open_ts_input();
            if (fd == -1) {
                LOG(WARNING)
                    << "DT2W won't work because no supported touchscreen input devices were found";
                return false;
            }
            struct input_event ev;
            ev.type = EV_SYN;
            ev.code = SYN_CONFIG;
            ev.value = enabled ? kInputEventWakeupModeOn : kInputEventWakeupModeOff;
            write(fd, &ev, sizeof(ev));
            close(fd);
            return true;
        }
        case Mode::GAME:
            on_game_mode_changed(enabled);
            return true;
        default:
            return false;
    }
}

}  // namespace impl
}  // namespace power
}  // namespace hardware
}  // namespace android
}  // namespace aidl
