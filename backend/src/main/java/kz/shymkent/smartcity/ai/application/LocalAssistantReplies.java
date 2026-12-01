package kz.shymkent.smartcity.ai.application;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Small, deterministic conversational layer. These replies work without an AI API key
 * and never claim to access private records or to have submitted any request.
 */
final class LocalAssistantReplies {
    private LocalAssistantReplies() {}

    record Reply(String text, double confidence) {}

    private static final Set<String> HELLOS = Set.of(
            "привет", "здравствуйте", "здравствуй", "здрасте", "салют",
            "сәлем", "салем", "сәлеметсіз", "бе", "ассалаумағалейкум", "hello", "hi", "hey");
    private static final Set<String> GOODBYES = Set.of("пока", "пока пока", "до свидания", "до встречи", "всего доброго",
            "сау бол", "сау болыңыз", "bye", "goodbye", "bye bye", "see you");

    static Optional<Reply> answer(String message, String preferredLanguage) {
        if (message == null || message.isBlank()) return Optional.empty();
        String clean = message.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ").trim().replaceAll("\\s+", " ");
        if (clean.isEmpty()) return Optional.empty();

        String lang = languageFor(clean, preferredLanguage);
        String[] words = clean.split(" ");
        boolean shortMessage = words.length <= 5;

        if (shortMessage && (onlyFrom(words, HELLOS) || clean.equals("good morning") || clean.equals("добрый день")
                || clean.equals("добрый вечер") || clean.equals("қайырлы күн"))) {
            return Optional.of(new Reply(switch (lang) {
                case "kk" -> "Сәлеметсіз бе! Мен Smart Shymkent көмекшісімін. Өтініш беру, оның мәртебесін тексеру немесе қабылдауға жазылу туралы сұраңыз. Қалай көмектесейін?";
                case "en" -> "Hello! I'm the Smart Shymkent assistant. I can explain how to submit a city issue, track an application or book an appointment. How can I help?";
                default -> "Привет! Я помощник Smart Shymkent. Могу объяснить, как отправить обращение, проверить его статус или записаться на приём. Чем помочь?";
            }, 0.95));
        }
        if (shortMessage && (clean.contains("как дела") || clean.contains("қалайсың")
                || clean.contains("how are you"))) {
            return Optional.of(new Reply(switch (lang) {
                case "kk" -> "Рақмет, көмектесуге дайынмын! Қандай сұрағыңыз бар?";
                case "en" -> "I'm ready to help! What would you like to know?";
                default -> "Спасибо, всё хорошо! Готов помочь. Что тебя интересует?";
            }, 0.9));
        }
        if (shortMessage && (clean.contains("спасибо") || clean.contains("благодарю")
                || clean.contains("рахмет") || clean.contains("рақмет") || clean.contains("thank you")
                || clean.equals("thanks"))) {
            return Optional.of(new Reply(switch (lang) {
                case "kk" -> "Оқасы жоқ! Тағы сұрағыңыз болса, жазыңыз.";
                case "en" -> "You're welcome! Ask anytime.";
                default -> "Пожалуйста! Если понадобится помощь, обращайся.";
            }, 0.95));
        }
        if (GOODBYES.contains(clean)) {
            return Optional.of(new Reply(switch (lang) {
                case "kk" -> "Сау болыңыз! Көмек керек болса, қайта жазыңыз.";
                case "en" -> "Goodbye! You're welcome back anytime.";
                default -> "До встречи! Если появятся вопросы, я здесь.";
            }, 0.95));
        }
        if (clean.contains("что ты умеешь") || clean.contains("чем ты можешь помочь")
                || clean.contains("можешь мне помочь") || clean.contains("можешь помочь")
                || clean.equals("помоги") || clean.equals("помощь") || clean.contains("нужна помощь")
                || clean.contains("на что ты можешь ответить") || clean.contains("на какие вопросы")
                || clean.contains("какие вопросы тебе") || clean.contains("о чем тебя можно спросить")
                || clean.contains("о чём тебя можно спросить") || clean.contains("в чем ты можешь помочь")
                || clean.contains("в чём ты можешь помочь") || clean.contains("кто ты")
                || clean.equals("help") || clean.contains("can you help")
                || clean.contains("what can you do") || clean.contains("what questions can you answer")
                || clean.contains("сен не істей аласың") || clean.contains("көмектесе аласың")
                || clean.contains("қалай көмектесе аласың")) {
            return Optional.of(new Reply(switch (lang) {
                case "kk" -> "Әрине, көмектесемін! Мен өтініш беру, оның мәртебесін қарау, қабылдауға жазылу және қала картасын пайдалану жолдарын түсіндіре аламын. Төмендегі «Не істей аламын?» түймесін басыңыз немесе сұрағыңызды жазыңыз. Қызметкерге өтініш жолдау да мүмкін, бірақ тікелей чат жоқ.";
                case "en" -> "Of course! I can guide you through submitting a city issue, tracking an application, booking an appointment and using the city map. Select 'What can I ask?' below or type your question. You can also send a written request to city staff; live chat is not available.";
                default -> "Я помощник Smart Shymkent. Могу объяснить, как подать обращение, проверить его статус, записаться на приём и пользоваться картой Шымкента. Нажми «Что я умею» под чатом или напиши свой вопрос. Если нужна помощь человека, можно отправить обращение сотрудникам — прямого онлайн-чата пока нет.";
            }, 0.9));
        }
        if (clean.contains("соедини с сотрудником") || clean.contains("соединить с сотрудником")
                || clean.contains("связаться с сотрудником") || clean.contains("позови оператора")
                || clean.contains("живой оператор") || clean.contains("human operator")
                || clean.contains("talk to a person") || clean.contains("қызметкермен байланыс")) {
            return Optional.of(new Reply(switch (lang) {
                case "kk" -> "Қызметкермен тікелей чат әзірге қосылмаған. Төмендегі «Қызметкерге өтініш» түймесін басып, сұрағыңызды өтініш ретінде жіберуге болады. Жіберер алдында мәтінді өзіңіз тексересіз.";
                case "en" -> "Live staff chat is not connected yet. Use the 'Write to city staff' button below to prepare a written request. You can review it before submitting.";
                default -> "Прямого чата с сотрудником пока нет. Нажми «Обратиться к сотруднику» под чатом: откроется форма обращения. Ты сможешь проверить текст и отправить его самостоятельно.";
            }, 0.9));
        }
        if (clean.contains("как пользоваться картой") || clean.contains("как открыть карту")
                || clean.contains("карта города") || clean.contains("городскую карту")
                || clean.contains("қала картасы") || clean.contains("city map")
                || clean.contains("how to use the map")) {
            return Optional.of(new Reply(switch (lang) {
                case "kk" -> "Порталдағы «Карта» бөлімін ашыңыз. Картадан аудандарды таңдап, ашық статистиканы көре аласыз. Көшелер мен спутниктік көрініс арасында ауысуға болады.";
                case "en" -> "Open the City Map section. Click a district to see available public statistics, and switch between street and satellite views.";
                default -> "Открой раздел «Карта». Нажми на район, чтобы посмотреть доступную публичную статистику, или переключись между режимами «Улицы» и «Спутник».";
            }, 0.8));
        }
        if (clean.contains("как подать жалоб") || clean.contains("подать обращени")
                || clean.contains("отправить обращени") || clean.contains("өтініш беру")
                || (clean.contains("өтініш") && clean.contains("қалай жібер"))
                || clean.contains("submit a complaint") || clean.contains("report an issue")
                || clean.contains("report a pothole")) {
            return Optional.of(new Reply(switch (lang) {
                case "kk" -> "Smart Shymkent порталында «Өтініш беру» бөлімін ашыңыз. Мәселенің түрін таңдап, мекенжайы мен сипаттамасын енгізіңіз; мүмкіндік болса, фотосурет тіркеңіз. Жіберілгеннен кейін берілген нөмірді сақтаңыз.";
                case "en" -> "Open the issue submission section of Smart Shymkent, choose a category, enter the location and a clear description, and attach a photo if available. Keep the reference number after submitting.";
                default -> "На портале Smart Shymkent открой раздел подачи обращения. Выбери категорию, укажи место и подробно опиши проблему. При необходимости добавь фото, а после отправки сохрани номер обращения.";
            }, 0.8));
        }
        if (clean.contains("как проверить статус") || clean.contains("где мое обращение")
                || clean.contains("мои обращения") || clean.contains("өтініш мәртебе")
                || clean.contains("track my complaint") || clean.contains("track my application")) {
            return Optional.of(new Reply(switch (lang) {
                case "kk" -> "Өтініштің мәртебесін «Менің өтініштерім» бөлімінде немесе қадағалау бетінде тексеріңіз. Аноним өтініш болса, берілген құпия код қажет болуы мүмкін.";
                case "en" -> "Check the My Applications or tracking page. For an anonymous application you may need the secret tracking token provided when it was submitted.";
                default -> "Статус обращения можно посмотреть в разделе «Мои обращения» или на странице отслеживания. Для анонимного обращения может потребоваться секретный токен, полученный при отправке.";
            }, 0.8));
        }
        if (clean.contains("как записаться") || clean.contains("запись на прием")
                || clean.contains("запись на приём") || clean.contains("қабылдауға жазыл")
                || clean.contains("book an appointment")) {
            return Optional.of(new Reply(switch (lang) {
                case "kk" -> "Порталдағы «Қабылдауға жазылу» бөлімін ашып, қызметті және қолжетімді уақытты таңдаңыз. Брондау аяқталса, растауды сақтаңыз.";
                case "en" -> "Open the booking section, choose a service and an available time slot. Save the confirmation after the booking succeeds.";
                default -> "Открой раздел электронной записи Smart Shymkent, выбери услугу и свободное время. После успешной записи сохрани подтверждение.";
            }, 0.8));
        }
        return Optional.empty();
    }

    private static boolean onlyFrom(String[] words, Set<String> allowed) {
        for (String word : words) if (!allowed.contains(word)) return false;
        return true;
    }

    private static String languageFor(String normalized, String preferred) {
        if (normalized.matches(".*[әғқңөұүһі].*") || normalized.contains("рахмет")
                || normalized.contains("салем")) return "kk";
        if (normalized.matches(".*[а-яё].*")) return "ru";
        if (normalized.matches(".*[a-z].*")) return "en";
        return Set.of("ru", "kk", "en").contains(preferred) ? preferred : "kk";
    }
}
