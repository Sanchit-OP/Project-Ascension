package com.ascension.firstwindow;

/** The few launcher arguments a window needs, in both spellings launchers use: {@code --width 1280}, {@code --width=1280}. */
final class Arguments {
    private Arguments() {
    }

    static String text(String[] arguments, String name, String otherwise) {
        String option = "--" + name;
        for (int i = 0; i < arguments.length; i++) {
            if (arguments[i].equals(option) && i + 1 < arguments.length) {
                return arguments[i + 1];
            }
            if (arguments[i].startsWith(option + "=")) {
                return arguments[i].substring(option.length() + 1);
            }
        }
        return otherwise;
    }

    static int number(String[] arguments, String name, int otherwise) {
        try {
            int value = Integer.parseInt(text(arguments, name, ""));
            return value > 0 ? value : otherwise;
        } catch (NumberFormatException absent) {
            return otherwise;
        }
    }

    static boolean has(String[] arguments, String name) {
        for (String argument : arguments) {
            if (argument.equals("--" + name)) {
                return true;
            }
        }
        return false;
    }
}
