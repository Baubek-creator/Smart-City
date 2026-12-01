import { useTranslation } from 'react-i18next';
import type { SupportedLanguage } from '../api/types';

const languages: { code: SupportedLanguage; label: string }[] = [
  { code: 'kk', label: 'ҚАЗ' },
  { code: 'ru', label: 'РУС' },
  { code: 'en', label: 'ENG' },
];

export default function LanguageSwitcher() {
  const { i18n } = useTranslation();
  return (
    <div className="language-switcher" role="group" aria-label="Language">
      {languages.map((lang) => (
        <button
          key={lang.code}
          type="button"
          aria-pressed={i18n.language === lang.code}
          onClick={() => i18n.changeLanguage(lang.code)}
        >
          {lang.label}
        </button>
      ))}
    </div>
  );
}
