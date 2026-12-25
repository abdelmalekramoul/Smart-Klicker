/*
 * Copyright (C) 2026 Smart Klicker contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
#include <errno.h>
#include <fcntl.h>
#include <linux/input.h>
#include <stdio.h>
#include <time.h>
#include <unistd.h>

/* Same as the maximum of events by report in the script. */
#define REPORT_MAX_EVENTS 64

/*
 * Plays touches on a touch screen device, each one at its exact time: touch_player <device> <script>
 *
 * Each line of the script is an event: its time in microseconds from the start, its type, its code and its value. The
 * events are written with the one ending their report (EV_SYN).
 */
int main(int argc, char **argv) {
    if (argc != 3) return 2;

    int device = open(argv[1], O_WRONLY);
    FILE *script = fopen(argv[2], "r");
    if (device < 0 || script == NULL) {
        perror("open");
        return 1;
    }

    struct timespec start;
    clock_gettime(CLOCK_MONOTONIC, &start);

    struct input_event report[REPORT_MAX_EVENTS] = {0};
    int count = 0;
    long long time_us;
    unsigned int type, code;
    int value;
    while (fscanf(script, "%lld %u %u %d", &time_us, &type, &code, &value) == 4) {
        report[count].type = type;
        report[count].code = code;
        report[count].value = value;
        count++;
        if (type != EV_SYN) {
            if (count == REPORT_MAX_EVENTS) return 3;
            continue;
        }

        long long time_ns = start.tv_nsec + time_us * 1000;
        struct timespec target = { start.tv_sec + time_ns / 1000000000, time_ns % 1000000000 };
        while (clock_nanosleep(CLOCK_MONOTONIC, TIMER_ABSTIME, &target, NULL) == EINTR) {}

        if (write(device, report, count * sizeof(report[0])) < 0) {
            perror("write");
            return 1;
        }
        count = 0;
    }
    return 0;
}
