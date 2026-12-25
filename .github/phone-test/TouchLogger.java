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
package com.smartklicker.touchlogger;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

/** The application used by phone_test.py: writes all the touches it receives in a file, and draws them. */
public class TouchLogger extends Activity {

    private FileWriter writer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            writer = new FileWriter(new File(getFilesDir(), "touches.txt"), true);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        setContentView(new TouchView(this));
    }

    @Override
    public void onBackPressed() {
        write("BACK " + SystemClock.uptimeMillis());
    }

    private void write(String line) {
        try {
            writer.write(line + "\n");
            writer.flush();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    /** One line by position: action, time, then the pointer id and its position on the screen for each finger. */
    private void write(MotionEvent event, float offsetX, float offsetY) {
        for (int position = 0; position < event.getHistorySize(); position++) {
            StringBuilder line = new StringBuilder("MOVE " + event.getHistoricalEventTime(position));
            for (int i = 0; i < event.getPointerCount(); i++) {
                line.append(' ').append(event.getPointerId(i))
                        .append(',').append(event.getHistoricalX(i, position) + offsetX)
                        .append(',').append(event.getHistoricalY(i, position) + offsetY);
            }
            write(line.toString());
        }

        String action;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: action = "DOWN"; break;
            case MotionEvent.ACTION_POINTER_DOWN: action = "POINTER_DOWN:" + event.getPointerId(event.getActionIndex()); break;
            case MotionEvent.ACTION_POINTER_UP: action = "POINTER_UP:" + event.getPointerId(event.getActionIndex()); break;
            case MotionEvent.ACTION_UP: action = "UP"; break;
            case MotionEvent.ACTION_CANCEL: action = "CANCEL"; break;
            default: action = "MOVE";
        }
        StringBuilder line = new StringBuilder(action + " " + event.getEventTime());
        for (int i = 0; i < event.getPointerCount(); i++) {
            line.append(' ').append(event.getPointerId(i))
                    .append(',').append(event.getX(i) + offsetX)
                    .append(',').append(event.getY(i) + offsetY);
        }
        write(line.toString());
    }

    private class TouchView extends View {

        private final Paint paint = new Paint();
        private final java.util.ArrayList<float[]> points = new java.util.ArrayList<>();

        TouchView(Context context) {
            super(context);
            paint.setColor(Color.rgb(0, 90, 200));
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) requestUnbufferedDispatch(event);
            write(event, event.getRawX() - event.getX(), event.getRawY() - event.getY());

            boolean isPress = event.getActionMasked() == MotionEvent.ACTION_DOWN
                    || event.getActionMasked() == MotionEvent.ACTION_POINTER_DOWN;
            for (int i = 0; i < event.getPointerCount(); i++) {
                points.add(new float[] { event.getX(i), event.getY(i), isPress ? 30f : 8f });
            }
            invalidate();
            return true;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            for (float[] point : points) canvas.drawCircle(point[0], point[1], point[2], paint);
        }
    }
}
