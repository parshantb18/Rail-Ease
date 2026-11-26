package in.railease;

import in.railease.dao.UserDao;
import java.util.Locale;

public final class SetupAdmin {
    public static void main(String[] args) throws Exception {
        if (args.length != 1 || args[0].length() > 100 || !args[0].matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))
            throw new IllegalArgumentException("Provide one valid administrator email address.");
        var console = System.console();
        if (console == null) throw new IllegalStateException("Run in a terminal with an interactive console.");
        char[] entered = console.readPassword("New administrator password (12–128 characters): ");
        if (entered == null) throw new IllegalArgumentException("Password is required.");
        try {
            if (entered.length < 12 || entered.length > 128) throw new IllegalArgumentException("Invalid password length.");
            new UserDao().create("RailEase Administrator", args[0].toLowerCase(Locale.ROOT), new String(entered), "ADMIN");
        } finally { java.util.Arrays.fill(entered, '\0'); }
        System.out.println("Administrator created.");
    }
}
