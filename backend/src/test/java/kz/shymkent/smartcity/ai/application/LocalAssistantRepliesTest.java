package kz.shymkent.smartcity.ai.application;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LocalAssistantRepliesTest {
    @Test
    void greetsInRussianEvenIfUiLanguageIsKazakh() {
        var response = LocalAssistantReplies.answer("Привет!", "kk").orElseThrow();
        assertTrue(response.text().contains("Привет"));
        assertTrue(response.confidence() > 0.7);
    }

    @Test
    void greetsInKazakh() {
        assertTrue(LocalAssistantReplies.answer("Сәлем", "ru").orElseThrow()
                .text().contains("Сәлеметсіз"));
    }

    @Test
    void greetsInEnglish() {
        assertTrue(LocalAssistantReplies.answer("Hello", "en").orElseThrow()
                .text().contains("Hello"));
    }

    @Test
    void answersCommonHelpAndNavigationQuestions() {
        assertTrue(LocalAssistantReplies.answer("Жолдағы шұңқыр туралы өтінішті қалай жіберемін?", "kk")
                .orElseThrow().text().contains("Өтініш беру"));
        assertTrue(LocalAssistantReplies.answer("How do I report a pothole?", "en")
                .orElseThrow().text().contains("issue submission"));
        assertTrue(LocalAssistantReplies.answer("Что ты умеешь?", "ru").orElseThrow()
                .text().contains("Smart Shymkent"));
        assertTrue(LocalAssistantReplies.answer("Как подать жалобу?", "ru").orElseThrow()
                .text().contains("обращени"));
        assertTrue(LocalAssistantReplies.answer("Спасибо", "ru").isPresent());
    }

    @Test
    void ordinaryWordsAreNotFarewells() {
        assertTrue(LocalAssistantReplies.answer("Как доехать до аэропорта?", "ru").isEmpty());
        assertTrue(LocalAssistantReplies.answer("Пока нет света, что делать?", "ru").isEmpty());
        assertTrue(LocalAssistantReplies.answer("Нужен good road repair", "ru").isEmpty());
        assertTrue(LocalAssistantReplies.answer("До свидания", "ru").orElseThrow().text().contains("До встречи"));
    }

    @Test
    void wordFormsMatchButShortWordsDoNot() {
        assertTrue(AskAssistantUseCase.sameWord("вывозят", "вывоз"));
        assertTrue(AskAssistantUseCase.sameWord("жалобы", "жалобу"));
        assertFalse(AskAssistantUseCase.sameWord("дом", "домен"));
    }

    @Test
    void doesNotHijackRealQuestionThatStartsWithHello() {
        assertTrue(LocalAssistantReplies.answer("Привет, как узнать актуальные тарифы на воду?", "ru")
                .isEmpty());
    }
}
