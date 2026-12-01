package kz.shymkent.smartcity.shared.valueobject;

/** The three languages every citizen-facing string/template must support. */
public enum Language {
    KK, RU, EN;

    public static Language fromCode(String code) {
        if (code == null) return KK;
        return switch (code.toLowerCase()) {
            case "ru" -> RU;
            case "en" -> EN;
            default -> KK;
        };
    }
}
