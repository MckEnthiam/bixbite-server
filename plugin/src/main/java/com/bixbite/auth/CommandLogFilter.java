package com.bixbite.auth;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Retire de la console les lignes « X issued server command: /login ... » (mots de passe en clair). Filtre log4j
 * branché par réflexion (log4j-core est fourni par Paper, sans dépendance de compilation) ; en cas d'échec, simple
 * avertissement.
 */
final class CommandLogFilter {

    private static final Pattern SECRET = Pattern.compile(
            "issued server command: /(login|l|log|register|reg|changepassword|changemdp)\\b", Pattern.CASE_INSENSITIVE);

    private CommandLogFilter() {
    }

    static void install(Logger logger) {
        try {
            Class<?> filterClass = Class.forName("org.apache.logging.log4j.core.Filter");
            Class<?> resultClass = Class.forName("org.apache.logging.log4j.core.Filter$Result");
            Object deny = enumValue(resultClass, "DENY");
            Object neutral = enumValue(resultClass, "NEUTRAL");
            Object filter = Proxy.newProxyInstance(CommandLogFilter.class.getClassLoader(), new Class<?>[]{filterClass},
                    (proxy, method, args) -> handle(proxy, method, args, deny, neutral));
            Object root = Class.forName("org.apache.logging.log4j.LogManager").getMethod("getRootLogger").invoke(null);
            root.getClass().getMethod("addFilter", filterClass).invoke(root, filter);
        } catch (Throwable e) {
            logger.warning("Filtre des commandes de connexion indisponible : les mots de passe peuvent apparaître dans la console"
                    + " (désactivez commands.log dans spigot.yml). " + e);
        }
    }

    private static Object handle(Object proxy, Method method, Object[] args, Object deny, Object neutral) {
        String name = method.getName();
        switch (name) {
            case "filter" -> {
                if (args == null) {
                    return neutral;
                }
                for (Object arg : args) {
                    String text = text(arg);
                    if (text != null && SECRET.matcher(text).find()) {
                        return deny;
                    }
                }
                return neutral;
            }
            case "getOnMismatch", "getOnMatch" -> {
                return neutral;
            }
            case "isStarted" -> {
                return true;
            }
            case "isStopped" -> {
                return false;
            }
            case "getState" -> {
                try {
                    Class<?> state = Class.forName("org.apache.logging.log4j.core.LifeCycle$State");
                    return enumValue(state, "STARTED");
                } catch (ClassNotFoundException e) {
                    return null;
                }
            }
            case "hashCode" -> {
                return System.identityHashCode(proxy);
            }
            case "equals" -> {
                return args != null && args.length == 1 && args[0] == proxy;
            }
            case "toString" -> {
                return "BixbiteCommandLogFilter";
            }
            default -> {
                return null;
            }
        }
    }

    private static String text(Object arg) {
        if (arg == null) {
            return null;
        }
        if (arg instanceof String s) {
            return s;
        }
        try {
            if (arg.getClass().getName().endsWith("LogEvent") || hasMethod(arg, "getMessage")) {
                Object message = arg.getClass().getMethod("getMessage").invoke(arg);
                if (message instanceof String s) {
                    return s;
                }
                if (message != null) {
                    return (String) message.getClass().getMethod("getFormattedMessage").invoke(message);
                }
            }
            if (hasMethod(arg, "getFormattedMessage")) {
                return (String) arg.getClass().getMethod("getFormattedMessage").invoke(arg);
            }
        } catch (Exception ignored) {
            // pas un message lisible
        }
        return null;
    }

    private static boolean hasMethod(Object target, String name) {
        try {
            target.getClass().getMethod(name);
            return true;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object enumValue(Class<?> type, String name) {
        return Enum.valueOf((Class<? extends Enum>) type, name);
    }
}
