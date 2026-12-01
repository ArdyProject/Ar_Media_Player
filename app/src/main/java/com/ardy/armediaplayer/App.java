package com.ardy.armediaplayer;

import android.app.Application;

import androidx.room.Room;

import com.ardy.armediaplayer.data.db.AppDatabase;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class App extends Application {

    private static App instance;
    private AppDatabase database;
    private final ExecutorService executor = Executors.newFixedThreadPool(2);

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        database = Room.databaseBuilder(this, AppDatabase.class, "ar_media.db")
                .fallbackToDestructiveMigration()
                .build();
    }

    public static App get() {
        return instance;
    }

    public AppDatabase db() {
        return database;
    }

    public ExecutorService io() {
        return executor;
    }
}
