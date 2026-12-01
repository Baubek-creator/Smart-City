import axios from 'axios';
import i18n from '../i18n';

/** The server explains refusals in English. These are the ones people meet, as [ru, kk]. */
const TRANSLATED: Record<string, [string, string]> = {
  'This password is too common or easy to guess.': [
    'Этот пароль слишком распространён или легко угадывается.',
    'Бұл құпиясөз тым жиі қолданылады немесе оңай табылады.',
  ],
  'The current password is wrong.': ['Текущий пароль неверен.', 'Қазіргі құпиясөз қате.'],
  'Too many attempts. Try again in 15 minutes.': [
    'Слишком много попыток. Повторите через 15 минут.',
    'Әрекет тым көп. 15 минуттан кейін қайталаңыз.',
  ],
  'Assign the task to an employee first.': [
    'Сначала назначьте исполнителя в разделе «Задачи».',
    'Алдымен «Тапсырмалар» бөлімінде орындаушыны тағайындаңыз.',
  ],
  'The complaint is already rated.': ['Обращение уже оценено.', 'Өтініш бағаланған.'],
  'Choose one day between 08:00 and 20:00.': [
    'Выберите один день с 08:00 до 20:00.',
    'Бір күнді 08:00–20:00 аралығында таңдаңыз.',
  ],
  'The image cannot be read.': ['Изображение не читается.', 'Сурет оқылмайды.'],
  'The image has too many pixels.': ['Изображение слишком большое.', 'Сурет тым үлкен.'],
  'The file extension does not match its content.': [
    'Расширение файла не соответствует содержимому.',
    'Файл кеңейтімі мазмұнына сәйкес келмейді.',
  ],
  'The location is outside Shymkent.': [
    'Точка находится за пределами Шымкента.',
    'Нүкте Шымкенттен тыс жерде.',
  ],
  'This category requires a location on the map.': [
    'Для этой категории укажите место на карте.',
    'Бұл санат үшін картадан орынды көрсетіңіз.',
  ],
  'A comment for the resident is required.': [
    'Напишите комментарий для жителя.',
    'Тұрғынға түсініктеме жазыңыз.',
  ],
  'A comment is required.': ['Напишите комментарий.', 'Түсініктеме жазыңыз.'],
  'Only the assignee or the head can update this task.': [
    'Задачу меняет исполнитель или руководитель отдела.',
    'Тапсырманы орындаушы немесе бөлім басшысы өзгертеді.',
  ],
  'The record was changed by someone else. Reload and try again.': [
    'Запись уже изменил другой сотрудник. Обновите страницу.',
    'Жазбаны басқа қызметкер өзгерткен. Бетті жаңартыңыз.',
  ],
  'You already have an appointment for this time.': [
    'У вас уже есть запись на это время.',
    'Бұл уақытқа жазылғансыз.',
  ],
  'This time slot is no longer available, or you already have the maximum of 3 active appointments.': [
    'Время уже занято, или у вас есть три активные записи.',
    'Уақыт бос емес немесе сізде үш белсенді жазылым бар.',
  ],
  'Check-in opens 30 minutes before the appointment.': [
    'Отметить приход можно за 30 минут до приёма.',
    'Келгенін қабылдауға 30 минут қалғанда белгілеуге болады.',
  ],
  'The appointment has not started yet.': ['Приём ещё не начался.', 'Қабылдау әлі басталған жоқ.'],
  'A no-show can be recorded 15 minutes after the start.': [
    'Неявку можно отметить через 15 минут после начала.',
    'Келмегенін басталғаннан кейін 15 минуттан соң белгілеуге болады.',
  ],
  'The appointment has already started.': ['Приём уже начался.', 'Қабылдау басталып кетті.'],
  'Appointment not found.': ['Запись не найдена.', 'Жазылым табылмады.'],
  'Slots can only be created in the future.': [
    'Время можно открыть только на будущее.',
    'Уақытты тек болашаққа ашуға болады.',
  ],
  'Resource is outside your department.': [
    'Эта запись относится к другому отделу.',
    'Бұл жазба басқа бөлімге қатысты.',
  ],
};

/** The server's reason in the interface language, or the given general text. */
export function errorMessage(error: unknown, fallback: string): string {
  const data = axios.isAxiosError(error)
    ? (error.response?.data as { message?: unknown } | undefined)
    : undefined;
  const message = typeof data?.message === 'string' ? data.message : '';
  const language = i18n.language?.split('-')[0];
  if (language === 'en') return message || fallback;
  return TRANSLATED[message]?.[language === 'kk' ? 1 : 0] ?? fallback;
}
