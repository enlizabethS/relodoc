package com.relodoc.telegram;

import java.util.*;

public final class TelegramText {
    private TelegramText() {}

    public static String text(boolean ru, String a, String b) {
        return ru ? a : b;
    }

    public static Object menu(TelegramSettings s, boolean ru) {
        return Map.of(
                "inline_keyboard",
                List.of(
                        List.of(
                                Map.of(
                                        "text",
                                        text(ru, "Открыть Relodoc ↗", "Open Relodoc ↗"),
                                        "web_app",
                                        Map.of("url", s.appUrl()))),
                        List.of(
                                Map.of(
                                        "text",
                                        text(ru, "Мои кейсы", "My cases"),
                                        "url",
                                        s.deepLink("cases")),
                                Map.of(
                                        "text",
                                        text(ru, "База знаний", "Knowledge base"),
                                        "url",
                                        s.deepLink("info"))),
                        List.of(
                                Map.of(
                                        "text",
                                        text(ru, "Привязать веб-аккаунт", "Link web account"),
                                        "web_app",
                                        Map.of("url", s.appUrl() + "?link=1"))),
                        List.of(
                                Map.of(
                                        "text",
                                        text(ru, "Калькулятор", "Calculator"),
                                        "url",
                                        s.deepLink("calculator")))));
    }

    public static String welcome(boolean ru) {
        return text(
                ru,
                "Relodoc · Ваш переезд, по порядку.\n\n"
                    + "5 маршрутов, личный чек-лист, сроки справок и локальная автопроверка PDF."
                    + " Собирайте пакет самостоятельно и приглашайте эксперта по необходимости.\n\n"
                    + "Откройте приложение для безопасного входа. Затем можно прислать PDF или фото"
                    + " сюда: бот предложит шаг и запросит подтверждение.\n"
                    + "/notify_on — включить личные уведомления\n"
                    + "/notify_off — выключить\n"
                    + "/cancel — отменить прикрепление\n"
                    + "/help — помощь и приватность",
                "Relodoc · A fresh start. An organised move.\n\n"
                    + "5 routes, personal checklists, expiry tracking and local PDF pre-checks."
                    + " Prepare independently and request expert feedback when needed.\n\n"
                    + "Open the app to sign in securely. Then send a PDF or photo here: choose a"
                    + " step and confirm before attaching.\n"
                    + "/notify_on — enable personal notifications\n"
                    + "/notify_off — disable\n"
                    + "/cancel — cancel attachment\n"
                    + "/help — help and privacy");
    }
}
