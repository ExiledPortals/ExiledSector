package exiledsector.i18n;

public final class IndefiniteArticle {

    private IndefiniteArticle() {
    }

    public static String before(String name) {
        boolean vowel = !name.isEmpty() && "aeiou".indexOf(Character.toLowerCase(name.charAt(0))) >= 0;
        return Translation.text(vowel ? "ui.infusedCraft.article.an" : "ui.infusedCraft.article.a");
    }
}
