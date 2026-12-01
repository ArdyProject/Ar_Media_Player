package com.ardyproject.armediaplayer.player;

import com.ardyproject.armediaplayer.model.MediaItemModel;

import java.util.ArrayList;

public class FloatingVideoManager {

    public interface PopupListener {
        void onOpenPopupRequested();
        void onClosePopupRequested();
    }

    private static ArrayList<MediaItemModel> pendingQueue = new ArrayList<>();
    private static int pendingIndex = 0;
    private static long pendingPositionMs = 0L;
    private static boolean hasPendingPopup = false;
    private static PopupListener activeListener;

    public static void setListener(PopupListener listener) {
        activeListener = listener;
        if (hasPendingPopup && activeListener != null) {
            activeListener.onOpenPopupRequested();
        }
    }

    public static void clearListener(PopupListener listener) {
        if (activeListener == listener) {
            activeListener = null;
        }
    }

    public static void startPopup(ArrayList<MediaItemModel> queue, int index, long positionMs) {
        pendingQueue = queue != null ? new ArrayList<>(queue) : new ArrayList<>();
        pendingIndex = Math.max(0, index);
        pendingPositionMs = Math.max(0L, positionMs);
        hasPendingPopup = !pendingQueue.isEmpty();
        if (hasPendingPopup && activeListener != null) {
            activeListener.onOpenPopupRequested();
        }
    }

    public static boolean hasPendingPopup() {
        return hasPendingPopup && !pendingQueue.isEmpty();
    }

    public static ArrayList<MediaItemModel> consumeQueue() {
        hasPendingPopup = false;
        return new ArrayList<>(pendingQueue);
    }

    public static int getPendingIndex() {
        return pendingIndex;
    }

    public static long getPendingPositionMs() {
        return pendingPositionMs;
    }

    public static void requestClose() {
        hasPendingPopup = false;
        if (activeListener != null) {
            activeListener.onClosePopupRequested();
        }
    }
}
