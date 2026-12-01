import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';
import LanguageDetector from 'i18next-browser-languagedetector';
import kk from './locales/kk.json';
import ru from './locales/ru.json';
import en from './locales/en.json';

function updateDocumentLanguage(language: string) {
  document.documentElement.lang = language.split('-')[0] || 'kk';
}
i18n.on('languageChanged', updateDocumentLanguage);

// KK is the default per roadmap Phase 12 backend task 3 ("Localized template
// rendering (KK default)") — kept consistent here for the UI too.
i18n
  .use(LanguageDetector)
  .use(initReactI18next)
  .init({
    resources: {
      kk: { translation: kk },
      ru: { translation: ru },
      en: { translation: en },
    },
    fallbackLng: 'kk',
    supportedLngs: ['kk', 'ru', 'en'],
    interpolation: { escapeValue: false },
    detection: { order: ['localStorage', 'navigator'], caches: ['localStorage'] },
  });

export default i18n;
