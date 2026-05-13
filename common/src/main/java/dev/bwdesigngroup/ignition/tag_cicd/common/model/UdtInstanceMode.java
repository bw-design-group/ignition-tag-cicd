package dev.bwdesigngroup.ignition.tag_cicd.common.model;

/**
 * Controls how UDT instance member tags are handled during export.
 *
 * @author Alex Spyksma
 */
public enum UdtInstanceMode {
    /**
     * Keep all member tags (default, preserves current behavior)
     */
    ALL("all", "All Members (Ignition Default)"),

    /**
     * Only keep member tags that have overrides (properties beyond name and tagType)
     */
    OVERRIDES_ONLY("minimalAllowOverride", "Minimal - Allow Overrides"),

    /**
     * Strip all member tags from UDT instances
     */
    NONE("minimalSkipOverride", "Minimal - Remove Overrides");

    private final String code;
    private final String displayName;

    UdtInstanceMode(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() {
        return code;
    }

    public String getDisplayName() {
        return displayName;
    }

    /**
     * Get the UdtInstanceMode from a string code.
     *
     * @param code the code to look up
     * @return the corresponding UdtInstanceMode, or ALL if not found
     */
    public static UdtInstanceMode fromCode(String code) {
        if (code == null) {
            return ALL;
        }
        for (UdtInstanceMode mode : values()) {
            if (mode.code.equalsIgnoreCase(code)) {
                return mode;
            }
        }
        return ALL;
    }
}
