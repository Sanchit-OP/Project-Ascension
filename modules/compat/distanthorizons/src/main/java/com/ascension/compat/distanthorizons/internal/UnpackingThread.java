package com.ascension.compat.distanthorizons.internal;

import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * One thread that unpacks the far land a server sends, in the order it came. It ends by itself after ten idle seconds, so nothing of a world that was left is
 * kept by it.
 */
public final class UnpackingThread {

    public static final Executor EXECUTOR = make();

    private UnpackingThread() {
    }

    private static Executor make() {
        ThreadPoolExecutor one = new ThreadPoolExecutor(1, 1, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), work -> {
            Thread thread = new Thread(work, "Ascension far land");
            thread.setDaemon(true);
            thread.setPriority(Thread.NORM_PRIORITY - 2);   // the picture first
            return thread;
        });
        one.allowCoreThreadTimeOut(true);
        return one;
    }
}
