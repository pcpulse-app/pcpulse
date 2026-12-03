package com.mdibrahim.minvoice;

import java.awt.Font;
import java.io.File;

public class FontLoader {
    public static Font load(String name) {
        try {
            return Font.createFont(Font.TRUETYPE_FONT, new File("/home/sandbox/build/mwifi/assets/" + name)).deriveFont(12f);
        } catch (Exception e) {
            return new Font("SansSerif", Font.PLAIN, 12);
        }
    }
}
