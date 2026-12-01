package kz.shymkent.smartcity.notification.infrastructure;

import kz.shymkent.smartcity.complaint.domain.ComplaintStatus;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Mail in the recipient's language. Contains no complaint text and no personal data besides the number. */
final class MailTexts {

    record Text(String subject, String body) {}

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.of("Asia/Almaty"));

    private MailTexts() {}

    static Text security(String lang, String kind) {
        int i = lang.equals("ru") ? 1 : lang.equals("en") ? 2 : 0;
        String what = (switch (kind) {
            case "PASSWORD" -> new String[]{"Құпиясөзіңіз өзгертілді.", "Ваш пароль изменён.", "Your password was changed."};
            case "MFA" -> new String[]{"Екі факторлы растау баптауы өзгертілді.", "Изменена двухфакторная защита.", "Your two-factor settings changed."};
            default -> new String[]{"Есептік жазбаңызға жаңа құрылғыдан кірді.", "Вход в учётную запись с нового устройства.", "Sign-in from a new device."};
        })[i];
        String advice = new String[]{" Бұл сіз болмасаңыз, құпиясөзді қалпына келтіріңіз.", " Если это были не вы, сбросьте пароль.", " If this was not you, reset your password."}[i];
        return new Text("Smart Shymkent: " + new String[]{"қауіпсіздік", "безопасность", "security"}[i], what + advice);
    }

    static Text status(String lang, String number, ComplaintStatus status) {
        return switch (lang) {
            case "ru" -> new Text("Smart Shymkent: статус обращения", "Статус обращения " + number + ": " + label(lang, status) + ".");
            case "en" -> new Text("Smart Shymkent: complaint status", "Complaint " + number + " status: " + label(lang, status) + ".");
            default -> new Text("Smart Shymkent: өтініш мәртебесі", number + " өтінішінің мәртебесі: " + label(lang, status) + ".");
        };
    }

    static Text received(String lang, String number, Instant due) {
        return switch (lang) {
            case "ru" -> new Text("Smart Shymkent: обращение принято", "Обращение " + number + " принято. Срок рассмотрения до " + TIME.format(due) + ".");
            case "en" -> new Text("Smart Shymkent: complaint received", "Complaint " + number + " received. It is due by " + TIME.format(due) + ".");
            default -> new Text("Smart Shymkent: өтініш қабылданды", number + " өтініші қабылданды. Қарау мерзімі: " + TIME.format(due) + ".");
        };
    }

    static Text booked(String lang, String code, Instant start) {
        return switch (lang) {
            case "ru" -> new Text("Smart Shymkent: запись на приём", "Вы записаны на " + TIME.format(start) + ". Код записи: " + code + ".");
            case "en" -> new Text("Smart Shymkent: appointment", "Your appointment is on " + TIME.format(start) + ". Code: " + code + ".");
            default -> new Text("Smart Shymkent: қабылдауға жазылу", "Сіз " + TIME.format(start) + " уақытына жазылдыңыз. Код: " + code + ".");
        };
    }

    static Text assigned(String lang, String title, Instant due) {
        String until = due == null ? "" : " " + TIME.format(due);
        return switch (lang) {
            case "ru" -> new Text("Smart Shymkent: новая задача", "Вам назначена задача «" + title + "». Срок:" + until + ".");
            case "en" -> new Text("Smart Shymkent: new task", "A task was assigned to you: " + title + ". Due:" + until + ".");
            default -> new Text("Smart Shymkent: жаңа тапсырма", "Сізге тапсырма берілді: " + title + ". Мерзімі:" + until + ".");
        };
    }

    private static String label(String lang, ComplaintStatus s) {
        int i = lang.equals("ru") ? 1 : lang.equals("en") ? 2 : 0;
        return (switch (s) {
            case SUBMITTED -> new String[]{"тіркелді", "подано", "submitted"};
            case UNDER_REVIEW -> new String[]{"қаралуда", "на рассмотрении", "under review"};
            case ASSIGNED -> new String[]{"орындаушы тағайындалды", "назначен исполнитель", "assigned"};
            case IN_PROGRESS -> new String[]{"орындалуда", "в работе", "in progress"};
            case RESOLVED -> new String[]{"шешілді", "решено", "resolved"};
            case REJECTED -> new String[]{"қабылданбады", "отклонено", "rejected"};
            case CLOSED -> new String[]{"жабылды", "закрыто", "closed"};
        })[i];
    }
}
