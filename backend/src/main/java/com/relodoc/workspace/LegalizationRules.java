package com.relodoc.workspace;

import com.relodoc.checklist.ChecklistItem;

public final class LegalizationRules {
    private LegalizationRules() {}

    public static void initialize(ChecklistItem i) {
        String key = i.getStepKey() == null ? "" : i.getStepKey();
        boolean applies =
                i.isDocumentRequired()
                        && java.util.Set.of(
                                        "POLICE",
                                        "DEGREE",
                                        "DIPLOMA",
                                        "FAMILY_MARRIAGE",
                                        "CHILD_BIRTH")
                                .contains(key);
        String country = java.util.Objects.toString(i.getRelocationCase().getCountryCode(), "");
        String ru =
                switch (country) {
                    case "AT", "DE" ->
                            "Присяжный / уполномоченный переводчик (Gerichtlich beeideter"
                                    + " Dolmetscher / beglaubigte Übersetzung): уточните допустимый"
                                    + " формат у ведомства.";
                    case "ES" ->
                            "Присяжный перевод Traducción Jurada: уточните требования UGE /"
                                    + " консульства.";
                    case "PT" ->
                            "Заверенный перевод на португальский в форме, принимаемой консульством"
                                    + " / AIMA.";
                    default ->
                            "Заверенный перевод в форме, принимаемой ведомством; проверьте"
                                    + " необходимость консульской легализации вместо апостиля.";
                };
        String en =
                switch (country) {
                    case "AT", "DE" ->
                            "Sworn / authorised translator (Gerichtlich beeideter Dolmetscher /"
                                + " beglaubigte Übersetzung): confirm the accepted format with the"
                                + " authority.";
                    case "ES" ->
                            "Sworn translation (Traducción Jurada): confirm UGE / consular"
                                    + " requirements.";
                    case "PT" ->
                            "Certified Portuguese translation in a form accepted by the consulate /"
                                    + " AIMA.";
                    default ->
                            "Certified translation accepted by the authority; check whether"
                                    + " consular legalisation is needed instead of an apostille.";
                };
        i.configureLegalization(
                applies && !country.equals("AE"), applies, applies ? ru : "", applies ? en : "");
    }
}
