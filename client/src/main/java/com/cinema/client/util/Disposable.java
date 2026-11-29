package com.cinema.client.util;

/** Pages that own timers or media players implement this so they can be cleaned up on navigation. */
public interface Disposable {
    void dispose();
}
