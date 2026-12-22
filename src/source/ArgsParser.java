package source;
import java.util.*;
import java.util.function.Function;


public class ArgsParser {
    private final Map<String, Object> parsedArgs = new LinkedHashMap<>();
    private final Map<String, String> descriptions = new LinkedHashMap<>();
    private final List<String> positionalArgs = new ArrayList<>();
    private final Set<String> flags = new LinkedHashSet<>();
    private final Map<String, String> aliases = new LinkedHashMap<>();
    private final Set<String> requiredArgs = new LinkedHashSet<>();
    private String outputDescription = "";

    public ArgsParser() {

    }

    public ArgsParser(String outputDescription) {
        this.outputDescription = outputDescription;
    }

    public ArgsParser setOutput(String outputDescription) {
        this.outputDescription = outputDescription;
        return this;
    }

    public ArgsParser addArgument(String name, String description, boolean required) {
        if (required) {
            requiredArgs.add(name);
        }
        descriptions.put(name, description);
        return this;
    }

    public ArgsParser addArgument(String name, String alias, String description, boolean required) {
        if (required) {
            requiredArgs.add(name);
        }
        descriptions.put(name, description);
        aliases.put(alias, name);
        aliases.put(name, alias);
        return this;
    }

    public ArgsParser parse(String[] args) {
        return parse(args, true);
    }

    /**
     * @param args parameters
     * @param strict
     */
    public ArgsParser parse(String[] args, boolean strict) {
        parsedArgs.clear();
        positionalArgs.clear();
        flags.clear();

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];

            if (arg.startsWith("--")) {
                // --key=value or --key value or --flag
                handleLongArg(args, i);
                if (!arg.contains("=")) i++;
            } else if (arg.startsWith("-")) {
                // -k=value or -k value or -f
                handleShortArg(args, i);
                if (!arg.contains("=")) i++;
            } else {
                positionalArgs.add(arg);
            }
        }

        if (strict) {
            checkRequiredArgs();
        }

        return this;
    }

    private void handleLongArg(String[] args, int index) {
        String arg = args[index];
        String[] parts = arg.substring(2).split("=", 2);
        String key = parts[0];

        if (parts.length == 2) {
            // --key=value
            parsedArgs.put(key, parts[1]);
        } else if (index + 1 < args.length && !isOption(args[index + 1])) {
            // --key value
            parsedArgs.put(key, args[index + 1]);
        } else {
            // --flag
            flags.add(key);
            parsedArgs.put(key, true);
        }
    }

    private void handleShortArg(String[] args, int index) {
        String arg = args[index];
        String[] parts = arg.substring(1).split("=", 2);
        String key = normalizeKey(parts[0]);

        if (parts.length == 2) {
            // -k=value
            parsedArgs.put(key, parts[1]);
        } else if (index + 1 < args.length && !isOption(args[index + 1])) {
            // -k value
            parsedArgs.put(key, args[index + 1]);
        } else if (parts[0].length() == 1) {
            // -f
            flags.add(key);
            parsedArgs.put(key, true);
        } else {
            // -abc
            for (char c : parts[0].toCharArray()) {
                String flagKey = String.valueOf(c);
                flags.add(flagKey);
                parsedArgs.put(flagKey, true);
            }
        }
    }

    private String normalizeKey(String key) {
        return aliases.getOrDefault(key, key);
    }

    private boolean isOption(String arg) {
        return arg.startsWith("-");
    }

    private Boolean parseBoolean(String value) {
        if (value == null) return true;
        String lower = value.toLowerCase();
        return lower.equals("true") || lower.equals("1") || lower.equals("yes");
    }

    private void checkRequiredArgs() {
        for (String required : requiredArgs) {
            if (!parsedArgs.containsKey(normalizeKey(required)) && !parsedArgs.containsKey(required) && !flags.contains(required)) {
                System.out.println(getUsage());
                System.exit(1);
            }
        }
    }

    public String getString(String key) {
        return getString(key, "");
    }

    public String getString(String key, String defaultValue) {
        Object value = parsedArgs.get(key);
        return value != null ? value.toString() : defaultValue;
    }

    public int getInt(String key) {
        return getInt(key, 0);
    }

    public int getInt(String key, int defaultValue) {
        try {
            Object value = parsedArgs.get(key);
            return value != null ? Integer.parseInt(value.toString()) : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public long getLong(String key) {
        return getLong(key, 0L);
    }

    public long getLong(String key, long defaultValue) {
        try {
            Object value = parsedArgs.get(key);
            return value != null ? Long.parseLong(value.toString()) : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public double getDouble(String key) {
        return getDouble(key, 0.0);
    }

    public double getDouble(String key, double defaultValue) {
        try {
            Object value = parsedArgs.get(key);
            return value != null ? Double.parseDouble(value.toString()) : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public boolean getBoolean(String key) {
        return getBoolean(key, false);
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        Object value = parsedArgs.get(key);
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        return value != null ? parseBoolean(value.toString()) : defaultValue;
    }

    public boolean has(String key) {
        return parsedArgs.containsKey(key) || flags.contains(key);
    }

    public List<String> getPositionalArgs() {
        return Collections.unmodifiableList(positionalArgs);
    }

    public Set<String> getFlags() {
        return Collections.unmodifiableSet(flags);
    }

    public Map<String, Object> getAll() {
        return Collections.unmodifiableMap(parsedArgs);
    }

    public String getUsage() {
        StringBuilder sb = new StringBuilder("Parameter description:\n");
        sb.append("Format: -k value, --key value, --key=value, -flag, --flag\n");
        sb.append("Parameters:\n");
        for (String name : descriptions.keySet()) {
            sb.append("\t--").append(name);
            if (aliases.get(name) != null) {
                sb.append(",-").append(aliases.get(name));
            }
//            if (requiredArgs.contains(name)) {
//                sb.append("\t\tRequired\n");
//            }
            sb.append("\n");
            sb.append("\t\t\t\t").append(descriptions.get(name)).append("\n");
        }
        if (!outputDescription.isEmpty()) {
            sb.append("Output: ").append(outputDescription).append("\n");
        }
        return sb.toString();
    }

}