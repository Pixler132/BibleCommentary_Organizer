package com.pixler132.commentary;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Finds the PC's sync server (ADR-0012): the addresses NsdManager finds for _commentary._tcp, then the typed
 * address, then the last address that answered. Each is tried with a real GET /manifest.json, because avahi also announces the PC's docker
 * addresses (172.17-19.x), which the tablet can't reach. The first that answers wins.
 */
final class PcFinder {
    record Found(String address, byte[] manifest) {}

    static final String SERVICE_TYPE = "_commentary._tcp";
    static final int DEFAULT_PORT = 8765;
    private static final long DISCOVERY_MS = 6000;

    private PcFinder() {}

    /** Runs on a worker thread. Null when nothing answered. */
    static Found find(Context context, String typed) {
        Set<String> addresses = new LinkedHashSet<>(discover(context));
        String own = fromTyped(typed);
        if (own != null) {
            addresses.add(own);
        }
        // mDNS can come back empty (Android 15 once resolved the service from its cache with only the PC's
        // IPv6 link-local address): the address that answered last time is the fallback.
        String last = Settings.lastGood(context);
        if (!last.isEmpty()) {
            addresses.add(last);
        }
        android.util.Log.i("PcFinder", "candidates " + addresses);
        for (String address : addresses) {
            try {
                Found found = new Found(address, get(address + "/manifest.json"));
                Settings.setLastGood(context, address);
                return found;
            } catch (IOException e) {
                android.util.Log.w("PcFinder", address + ": " + e);   // not reachable from here: try the next
            }
        }
        return null;
    }

    /** "192.168.1.8" or "192.168.1.8:8765" as http://192.168.1.8:8765, or null when nothing was typed. */
    static String fromTyped(String typed) {
        String text = typed == null ? "" : typed.trim();
        if (text.isEmpty()) {
            return null;
        }
        if (text.startsWith("http://")) {
            text = text.substring(7);
        }
        while (text.endsWith("/")) {
            text = text.substring(0, text.length() - 1);
        }
        return "http://" + (text.contains(":") ? text : text + ":" + DEFAULT_PORT);
    }

    private static List<String> discover(Context context) {
        NsdManager nsd = context.getSystemService(NsdManager.class);
        List<String> found = new ArrayList<>();
        CountDownLatch resolved = new CountDownLatch(1);
        NsdManager.DiscoveryListener listener = new NsdManager.DiscoveryListener() {
            @Override
            public void onStartDiscoveryFailed(String type, int error) {
                android.util.Log.w("PcFinder", "discovery failed: " + error);
                resolved.countDown();
            }
            @Override public void onStopDiscoveryFailed(String type, int error) {}
            @Override public void onDiscoveryStarted(String type) {}
            @Override public void onDiscoveryStopped(String type) {}
            @Override public void onServiceLost(NsdServiceInfo info) {}

            @Override
            public void onServiceFound(NsdServiceInfo info) {
                nsd.resolveService(info, new NsdManager.ResolveListener() {
                    @Override
                    public void onResolveFailed(NsdServiceInfo info, int error) {
                        android.util.Log.w("PcFinder", "resolve failed: " + error);
                    }

                    @Override
                    @SuppressWarnings("deprecation")  // getHost: the only way before API 34
                    public void onServiceResolved(NsdServiceInfo info) {
                        List<InetAddress> hosts = Build.VERSION.SDK_INT >= 34 ? info.getHostAddresses()
                                : List.of(info.getHost());
                        android.util.Log.i("PcFinder", "resolved " + hosts + " port " + info.getPort());
                        boolean any = false;
                        synchronized (found) {
                            for (InetAddress host : hosts) {
                                if (host instanceof Inet4Address) {
                                    found.add("http://" + host.getHostAddress() + ":" + info.getPort());
                                    any = true;
                                }
                            }
                        }
                        if (any) {
                            resolved.countDown();   // only an IPv4 address ends the wait; else wait it out
                        }
                    }
                });
            }
        };
        nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener);
        try {
            resolved.await(DISCOVERY_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            nsd.stopServiceDiscovery(listener);
        } catch (IllegalArgumentException ignored) {
            // discovery never started
        }
        synchronized (found) {
            return new ArrayList<>(found);
        }
    }

    private static byte[] get(String url) throws IOException {
        HttpURLConnection http = (HttpURLConnection) new URL(url).openConnection();
        http.setConnectTimeout(3000);   // an address that can't be reached fails fast
        // The first manifest after the server starts hashes every finished file on the PC: minutes.
        http.setReadTimeout(20 * 60 * 1000);
        try {
            if (http.getResponseCode() != 200) {
                throw new IOException("HTTP " + http.getResponseCode());
            }
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            try (InputStream in = http.getInputStream()) {
                byte[] buffer = new byte[1 << 16];
                int n;
                while ((n = in.read(buffer)) > 0) {
                    body.write(buffer, 0, n);
                }
            }
            return body.toByteArray();
        } finally {
            http.disconnect();
        }
    }
}
