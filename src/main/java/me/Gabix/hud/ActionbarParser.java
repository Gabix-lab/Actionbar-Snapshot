package me.Gabix.hud;

import me.Gabix.boss.BossMonitor;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ActionbarParser {
    private static Text lastParsedText;
    private static final Pattern MANA_PATTERN = Pattern.compile("§b(\\d+)§8/§b(\\d+)");
    private static final Pattern DAMAGE_PATTERN = Pattern.compile("Sebzés:\\s*.*?§f(\\d+)");

    public static void updateText(Text text, ManaManager manaManager) {
        if (text == null) return;

        if (text == lastParsedText) return;

        String cleanText = text.getString();

        boolean maybeMana = cleanText.indexOf('/') >= 0;
        boolean maybeDmg = cleanText.contains("Sebz");

        if (!maybeMana && !maybeDmg) {
            lastParsedText = text;
            return;
        }

        lastParsedText = text;
        String rawText = toRawLegacyText(text).replace("&", "§");

        if (maybeMana) {
            Matcher manaMatcher = MANA_PATTERN.matcher(rawText);
            if (manaMatcher.find()) {
                try {
                    manaManager.setCurrentMana(Integer.parseInt(manaMatcher.group(1)));
                    manaManager.setMaxMana(Integer.parseInt(manaMatcher.group(2)));
                } catch (NumberFormatException ignored) {}
            }
        }

        if (maybeDmg) {
            Matcher dmgMatcher = DAMAGE_PATTERN.matcher(rawText);
            if (dmgMatcher.find()) {
                try {
                    int foundDamage = Integer.parseInt(dmgMatcher.group(1));
                    manaManager.setCurrentDamage(foundDamage);
                    BossMonitor.setCurrentDamage(foundDamage);
                } catch (NumberFormatException ignored) {}
            }
        }
    }

    private static String toRawLegacyText(Text text) {
        if (text == null) return "";
        StringBuilder raw = new StringBuilder();
        text.visit((style, string) -> {
            if (style != null) {
                if (style.getColor() != null) {
                    String colorName = style.getColor().getName();
                    if (colorName != null && colorName.startsWith("#") && colorName.length() == 7) {
                        raw.append("&x");
                        for (int i = 1; i < 7; i++) {
                            raw.append("&").append(Character.toLowerCase(colorName.charAt(i)));
                        }
                    } else {
                        switch (colorName) {
                            case "black": raw.append("&0"); break;
                            case "dark_blue": raw.append("&1"); break;
                            case "dark_green": raw.append("&2"); break;
                            case "dark_aqua": raw.append("&3"); break;
                            case "dark_red": raw.append("&4"); break;
                            case "dark_purple": raw.append("&5"); break;
                            case "gold": raw.append("&6"); break;
                            case "gray": raw.append("&7"); break;
                            case "dark_gray": raw.append("&8"); break;
                            case "blue": raw.append("&9"); break;
                            case "green": raw.append("&a"); break;
                            case "aqua": raw.append("&b"); break;
                            case "red": raw.append("&c"); break;
                            case "light_purple": raw.append("&d"); break;
                            case "yellow": raw.append("&e"); break;
                            case "white": raw.append("&f"); break;
                            default: break;
                        }
                    }
                }
                if (style.isObfuscated()) raw.append("&k");
                if (style.isBold()) raw.append("&l");
                if (style.isStrikethrough()) raw.append("&m");
                if (style.isUnderlined()) raw.append("&n");
                if (style.isItalic()) raw.append("&o");
            }
            raw.append(string);
            return Optional.empty();
        }, Style.EMPTY);
        return raw.toString();
    }
}
