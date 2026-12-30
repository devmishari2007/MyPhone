package com.defha.waffirha.protection;

import android.content.Context;

/**
 * Public-build stand-in for the release integrity guard.
 *
 * Official releases are signed with the developer's key and carry an
 * additional native integrity check that is not part of this repository.
 * Builds from this source therefore run without that check and are not
 * signed with the official key; they cannot update an official install.
 * Contact links below are the developer's public links.
 */
public final class Guard {
    private Guard() {
    }

    private static final String[] LINKS = {
        "https://wa.me/967784419191",
        "https://t.me/TheLoneSpider",
        "https://t.me/TheLoneSpiderDev",
        "https://instagram.com/dev_mishari",
        "https://youtube.com/@thelonespiderdev",
        "https://github.com/devmishari2007/MyPhone"
    };

    public static boolean ok(Context context) {
        return true;
    }

    public static boolean okFresh(Context context) {
        return true;
    }

    public static String link(Context context, int index) {
        return index >= 0 && index < LINKS.length ? LINKS[index] : null;
    }
}
