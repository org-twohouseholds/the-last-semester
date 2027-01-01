package com.extracreditstudios.thelastsemester.android;

import android.os.Bundle;
import android.os.SystemClock;

import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;

/** Launches the Android application. */
public class AndroidLauncher extends AndroidApplication {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AndroidApplicationConfiguration configuration = new AndroidApplicationConfiguration();
        configuration.useImmersiveMode = true; // Recommended, but not required.
        configuration.useAccelerometer = false; // vom Spiel nicht genutzt
        configuration.useCompass = false;       // vom Spiel nicht genutzt
        initialize(new TheLastSemesterGame(SystemClock::elapsedRealtimeNanos), configuration);
    }
}
