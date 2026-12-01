# Как устроен код Smart Shymkent

## Одна заявка от кнопки до базы

Представь, что житель сообщает о яме и прикладывает фотографию. Чтобы проследить этот запрос в IDEA, дважды нажми Shift и вводи по очереди имена файлов из таблицы. В Java сочетание Ctrl+B на вызове ведёт к объявлению метода.

| Шаг | Где читать | Что происходит |
|---|---|---|
| 1. Открытие формы | main.tsx → App.tsx → AppRoutes.tsx → SubmitComplaintPage.tsx | React запускает приложение. Маршрутизатор выбирает страницу. Форма хранит текст, категорию, координаты и файл в состоянии компонента. Перед отправкой она ждёт завершения проверки сессии. |
| 2. Отправка | complaintsApi.ts → client.ts | Клиент преобразует значения формы в JSON и отправляет POST /api/complaints. Если есть access token, Axios добавляет заголовок Authorization. |
| 3. Приём запроса | SecurityConfig.java → JwtAuthenticationFilter.java → ComplaintController.java | Сервер допускает анонимную подачу. Для вошедшего жителя идентификатор берётся из проверенного контекста безопасности. Контроллер собирает команду для прикладного слоя. |
| 4. Выбор отдела | SubmitComplaintUseCase.java, методы submit и persist | При пустой категории вызывается классификатор. Затем начинается транзакция. По выбранной категории сервер ищет департамент и проверяет, обязательны ли координаты. Вынесение классификации за пределы транзакции сокращает время удержания соединения с БД. |
| 5. Сохранение | Complaint.java → ComplaintRepository.java → ComplaintCreatedTaskListener.java | Сервер выдаёт номер CMP, создаёт запись обращения и публикует событие. Обработчик до фиксации транзакции создаёт поручение. Так одна подача появляется и в кабинете жителя, и в работе отдела. |
| 6. Фотография | SubmitComplaintPage.tsx → UploadAttachmentUseCase.java → LocalFileStorageService.java | После успешного создания обращения браузер отправляет файл отдельным запросом с ID обращения. Поэтому при ошибке загрузки фото обращение уже существует. Восстановление из резервной копии требует и базы, и каталога файлов. |
| 7. Ответ жителю | UpdateComplaintStatusUseCase.java → SmtpNotificationListener.java → OutboxDelivery.java | Сотрудник меняет статус, сервер проверяет департамент и добавляет запись истории. Для именного обращения с включённой почтой сообщение попадает в очередь PostgreSQL. Отдельный обработчик отправляет письмо и переносит следующую попытку при ошибке SMTP. |
| 8. Результат | MyComplaintsPage.tsx, TrackComplaintPage.tsx, RateComplaintUseCase.java | Житель видит ход работы и может оценить решённое обращение. Для анонимного отслеживания предусмотрен секрет, выданный при подаче. |

Номер CMP нужен человеку для переписки со службой. Внутренний UUID связывает обращение с задачей и вложениями. Анонимный токен подтверждает право прочитать детали. Эти три значения стоит различать при чтении DTO и при отладке.

## Как читать слои Java

Приложение запускает SmartShymkentApplication. Backend собран как модульный монолит. Контроллеры разных предметных областей работают в одном процессе Spring Boot. В пакете presentation ищи HTTP-метод, адрес, входной DTO и правило авторизации. В application ищи порядок действий, транзакцию и проверки конкретной записи. В domain находятся состояния объектов и бизнес-правила. В infrastructure ищи репозитории, SQL и адаптеры внешних сервисов. Некоторые небольшие модули обращаются к JdbcTemplate прямо из контроллера.

| Пакет | Ответственность и пример для чтения |
|---|---|
| auth | Регистрация, пароль, вход, MFA и сессии. LoginUseCase проверяет данные пользователя, IssueTokensForUserUseCase выпускает токены, RefreshTokenUseCase обновляет сессию. |
| user, admin | Профиль жителя или сотрудника, каталог сотрудников и административные операции. У контроллера администратора политика доступа задана на уровне класса. |
| complaint, task | Обращение хранит проблему жителя и историю решения. Поручение хранит исполнителя, срок и внутренние комментарии. Изменение одного объекта и изменение другого проходят через отдельные прикладные операции. |
| referencedata | Категории, районы, услуги и департаменты. От связи категории с департаментом зависит маршрутизация обращения. |
| filestorage | Проверка загружаемого файла и запись содержимого в локальное хранилище. Контроллер обращения отвечает за доступ к вложению. |
| appointment | Создание слотов, бронирование, отмена и обслуживание посетителя. BookAppointmentUseCase отвергает прошедший слот. Вызов flush запускает ограничения БД до выхода из метода, чтобы конфликт вместимости вернулся клиенту как HTTP 409. |
| gis, fleet | GIS собирает публичные районные агрегаты и служебные точки обращений. Fleet принимает координаты транспорта и формирует снимок автопарка. DemoTelemetrySimulator поставляет демонстрационные перемещения в dev. |
| ai | AskAssistantUseCase управляет диалогом, историей и базой знаний. CategorizeComplaintUseCase предлагает категорию. ForecastComplaintVolumeUseCase вычисляет прогноз из месячных рядов: среднее последних месяцев с поправкой на линейный тренд и нижней границей ноль. Это три разных пути выполнения. |
| dashboard, opendata | Дашборд объединяет показатели обращений и задач для сотрудника. Открытые данные публикуют каталог и содержимое наборов по slug. |
| notification, audit | Почтовая доставка и журнал действий. Для восстановления пароля проследи цепочку от RequestPasswordResetUseCase до записи в mail_outbox и обработки одноразового токена в ConfirmPasswordResetUseCase. |
| shared, devdata, report | Shared содержит общие типы, безопасность и обработку исключений. Devdata создаёт демонстрационные данные. Пакет report содержит описания пакетов, отдельной реализации отчётного сервиса в нём нет. |

## Вход и разграничение доступа

В браузере AuthContext.tsx управляет пользователем, tokenStore.ts хранит access token в памяти, а client.ts обновляет его через refresh cookie. После перезагрузки страницы браузер восстанавливает сессию. Состояние загрузки важно: иначе форма может принять вошедшего жителя за анонимного.

На сервере проверка идёт в несколько этапов. Фильтр JWT проверяет токен и действующую сессию. Фильтр MFA ограничивает доступ сотрудника до завершения настройки. Затем Spring проверяет правило контроллера, а прикладной код проверяет владельца либо департамент конкретной записи. Для навигации по обработчикам открой [матрицу HTTP-маршрутов](access-matrix-ru.md).

## Что искать в PostgreSQL

В pgAdmin раскрой базу проекта и раздел Schemas. В complaint.complaints видны исходные обращения, в task.tasks — поручения, в identity.sessions — сессии, в notify.mail_outbox — обычные письма, ожидающие доставки. После успешной отправки обработчик удаляет письмо из очереди. Текущее отсутствие строк в ней совместимо с успешной доставкой.

Структура базы описана версионированными миграциями Flyway. В V1–V4 определены основные схемы и таблицы. Последующие версии добавляют ограничения, справочники и функции. Например, V14 относится к конкурентному бронированию, V17 создаёт почтовую очередь, V18 хранит общие лимиты запросов, V19 добавляет признак MFA в сессию, V20 добавляет категорию образования.

## Как проверить своё понимание

1. Открой frontend/e2e/staff-resolution.spec.ts. В нём два независимых браузерных сеанса: житель подаёт обращение, сотрудник меняет статус, житель читает комментарий и сохраняет оценку. Сопоставь каждое действие с методом из первой таблицы.
2. Открой infrastructure/tests/complaint-flow.test.mjs. Этот сценарий обращается к API напрямую. Он помогает отделить ошибку страницы от ошибки серверной операции.
3. Для проблемы по конкретному адресу найди маршрут в AppRoutes.tsx, соответствующий API-клиент в features, затем аннотацию Mapping на контроллере. Для проблемы с данными проследи вызов до репозитория и соответствующей миграции.
4. Настройки запуска находятся в docker-compose.yml, docker-compose.override.yml и backend/src/main/resources/application*.yml. Конфигурация промышленного развёртывания лежит в infrastructure. Результаты ранее выполненных проверок приведены в [отчёте о пилоте](pilot-readiness-2026-11-24-ru.md).

## Указатель исходников

Ниже перечислены 229 Java-файлов реализации и 59 файлов TypeScript, CSS и JSON из frontend/src. После имени Java-файла указаны явно объявленные публичные методы, которые удалось выделить из исходника. Ссылки ведут к полной реализации, включая внутренние методы. Служебные package-info.java, зависимости, медиафайлы и результаты сборки в указатель не входят.

### SmartShymkentApplication.java

- [SmartShymkentApplication.java](../backend/src/main/java/kz/shymkent/smartcity/SmartShymkentApplication.java) — `main`

### admin

- [AdminController.java](../backend/src/main/java/kz/shymkent/smartcity/admin/presentation/AdminController.java) — `from`, `users`, `status`, `audit`

### ai

- [AskAssistantUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/ai/application/AskAssistantUseCase.java) — `ask`, `transcript`
- [CategorizeComplaintUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/ai/application/CategorizeComplaintUseCase.java) — `suggest`
- [CityAssistantPersona.java](../backend/src/main/java/kz/shymkent/smartcity/ai/application/CityAssistantPersona.java) — `instructions`
- [ComplaintCategorySuggestion.java](../backend/src/main/java/kz/shymkent/smartcity/ai/application/ComplaintCategorySuggestion.java)
- [ForecastComplaintVolumeUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/ai/application/ForecastComplaintVolumeUseCase.java) — `forecast`
- [LocalAssistantReplies.java](../backend/src/main/java/kz/shymkent/smartcity/ai/application/LocalAssistantReplies.java)
- [ConversationSession.java](../backend/src/main/java/kz/shymkent/smartcity/ai/domain/ConversationSession.java) — `getAccessTokenHash`, `setAccessTokenHash`, `escalate`, `getId`, `getCitizenId`, `getPseudonym`, `getLanguage`, `isEscalated`, `getCreatedAt`
- [ForecastPoint.java](../backend/src/main/java/kz/shymkent/smartcity/ai/domain/ForecastPoint.java)
- [KbArticle.java](../backend/src/main/java/kz/shymkent/smartcity/ai/domain/KbArticle.java) — `getId`, `getSlug`, `getStatus`, `isSensitive`, `getCreatedBy`, `getReviewedBy`, `getPublishedAt`, `getCreatedAt`, `getUpdatedAt`
- [KbArticleStatus.java](../backend/src/main/java/kz/shymkent/smartcity/ai/domain/KbArticleStatus.java)
- [KbArticleTranslation.java](../backend/src/main/java/kz/shymkent/smartcity/ai/domain/KbArticleTranslation.java) — `getArticleId`, `getLanguage`, `getTitle`, `getBody`
- [KbArticleTranslationId.java](../backend/src/main/java/kz/shymkent/smartcity/ai/domain/KbArticleTranslationId.java) — `equals`, `hashCode`
- [Urgency.java](../backend/src/main/java/kz/shymkent/smartcity/ai/domain/Urgency.java)
- [ConversationMessageDao.java](../backend/src/main/java/kz/shymkent/smartcity/ai/infrastructure/ConversationMessageDao.java) — `insert`, `findBySession`
- [ConversationSessionRepository.java](../backend/src/main/java/kz/shymkent/smartcity/ai/infrastructure/ConversationSessionRepository.java)
- [KbArticleRepository.java](../backend/src/main/java/kz/shymkent/smartcity/ai/infrastructure/KbArticleRepository.java)
- [KbArticleTranslationRepository.java](../backend/src/main/java/kz/shymkent/smartcity/ai/infrastructure/KbArticleTranslationRepository.java)
- [LlmChatClient.java](../backend/src/main/java/kz/shymkent/smartcity/ai/infrastructure/LlmChatClient.java) — `isAvailable`, `complete`, `completeConversation`
- [RuleBasedComplaintClassifier.java](../backend/src/main/java/kz/shymkent/smartcity/ai/infrastructure/RuleBasedComplaintClassifier.java) — `classify`
- [AssistantController.java](../backend/src/main/java/kz/shymkent/smartcity/ai/presentation/AssistantController.java) — `chat`, `history`
- [ForecastController.java](../backend/src/main/java/kz/shymkent/smartcity/ai/presentation/ForecastController.java) — `forecast`
- [ChatRequest.java](../backend/src/main/java/kz/shymkent/smartcity/ai/presentation/dto/ChatRequest.java)

### appointment

- [BookAppointmentUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/appointment/application/BookAppointmentUseCase.java) — `book`
- [CancelAppointmentUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/appointment/application/CancelAppointmentUseCase.java) — `cancel`
- [GenerateTimeSlotsUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/appointment/application/GenerateTimeSlotsUseCase.java) — `generate`
- [ListAvailableSlotsUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/appointment/application/ListAvailableSlotsUseCase.java) — `availableForService`
- [ManageAppointmentUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/appointment/application/ManageAppointmentUseCase.java) — `checkIn`, `complete`, `markNoShow`
- [SlotSummary.java](../backend/src/main/java/kz/shymkent/smartcity/appointment/application/SlotSummary.java) — `from`
- [Appointment.java](../backend/src/main/java/kz/shymkent/smartcity/appointment/domain/Appointment.java) — `cancel`, `checkIn`, `complete`, `markNoShow`, `getId`, `getCitizenId`, `getTimeSlotId`, `getReferenceCode`, `getStatus`, `getBookedAt`, `getCancelledAt`, `getCheckedInAt`
- [AppointmentStatus.java](../backend/src/main/java/kz/shymkent/smartcity/appointment/domain/AppointmentStatus.java)
- [TimeSlot.java](../backend/src/main/java/kz/shymkent/smartcity/appointment/domain/TimeSlot.java) — `hasCapacity`, `getId`, `getServiceId`, `getStaffId`, `getStartsAt`, `getEndsAt`, `getCapacity`, `getBookedCount`, `getCreatedAt`
- [AppointmentRepository.java](../backend/src/main/java/kz/shymkent/smartcity/appointment/infrastructure/AppointmentRepository.java)
- [QrCodeGenerator.java](../backend/src/main/java/kz/shymkent/smartcity/appointment/infrastructure/QrCodeGenerator.java) — `generatePng`
- [TimeSlotRepository.java](../backend/src/main/java/kz/shymkent/smartcity/appointment/infrastructure/TimeSlotRepository.java)
- [AppointmentController.java](../backend/src/main/java/kz/shymkent/smartcity/appointment/presentation/AppointmentController.java) — `slots`, `generateSlots`, `book`, `mine`, `forSlot`, `cancel`, `checkIn`, `complete`, `noShow`
- [AppointmentResponse.java](../backend/src/main/java/kz/shymkent/smartcity/appointment/presentation/dto/AppointmentResponse.java) — `from`
- [BookAppointmentRequest.java](../backend/src/main/java/kz/shymkent/smartcity/appointment/presentation/dto/BookAppointmentRequest.java)
- [GenerateSlotsRequest.java](../backend/src/main/java/kz/shymkent/smartcity/appointment/presentation/dto/GenerateSlotsRequest.java)

### audit

- [AuditLogListener.java](../backend/src/main/java/kz/shymkent/smartcity/audit/infrastructure/AuditLogListener.java) — `onEvent`

### auth

- [ConfirmPasswordResetUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/auth/application/ConfirmPasswordResetUseCase.java) — `confirm`
- [EnrollMfaUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/auth/application/EnrollMfaUseCase.java) — `enroll`
- [IssueTokensForUserUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/auth/application/IssueTokensForUserUseCase.java) — `issue`
- [LoginUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/auth/application/LoginUseCase.java) — `login`
- [LogoutUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/auth/application/LogoutUseCase.java) — `logout`, `revokeSession`
- [RefreshTokenReplayDefense.java](../backend/src/main/java/kz/shymkent/smartcity/auth/application/RefreshTokenReplayDefense.java) — `revokeAll`
- [RefreshTokenUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/auth/application/RefreshTokenUseCase.java) — `refresh`
- [RegisterCitizenUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/auth/application/RegisterCitizenUseCase.java) — `register`
- [RequestPasswordResetUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/auth/application/RequestPasswordResetUseCase.java) — `requestReset`
- [VerifyCitizenEmailUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/auth/application/VerifyCitizenEmailUseCase.java) — `verify`
- [VerifyMfaUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/auth/application/VerifyMfaUseCase.java) — `verify`
- [AuthTokens.java](../backend/src/main/java/kz/shymkent/smartcity/auth/domain/AuthTokens.java)
- [LoginResult.java](../backend/src/main/java/kz/shymkent/smartcity/auth/domain/LoginResult.java) — `mfaRequired`, `mfaSetupRequired`, `success`
- [PasswordPolicy.java](../backend/src/main/java/kz/shymkent/smartcity/auth/domain/PasswordPolicy.java) — `validate`
- [AuthAuditEvent.java](../backend/src/main/java/kz/shymkent/smartcity/auth/domain/event/AuthAuditEvent.java) — `loginSucceeded`, `loginFailed`, `accountLocked`, `mfaEnrolled`, `passwordResetRequested`, `passwordResetCompleted`, `loggedOut`, `registered`
- [EmailVerificationToken.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/EmailVerificationToken.java) — `isValid`, `markUsed`, `getUserId`
- [EmailVerificationTokenRepository.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/EmailVerificationTokenRepository.java)
- [JwtAuthenticationFilter.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/JwtAuthenticationFilter.java)
- [JwtTokenProvider.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/JwtTokenProvider.java) — `generateAccessToken`, `parseAndValidate`, `parsePrincipal`
- [LoginRateLimitFilter.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/LoginRateLimitFilter.java)
- [MfaEnforcementFilter.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/MfaEnforcementFilter.java)
- [MfaLegacySecretMigration.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/MfaLegacySecretMigration.java)
- [MfaSecretProtector.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/MfaSecretProtector.java) — `encrypt`, `decrypt`
- [PasswordEncoderConfig.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/PasswordEncoderConfig.java) — `passwordEncoder`
- [PasswordResetToken.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/PasswordResetToken.java) — `isValid`, `markUsed`, `getId`, `getUserId`, `getTokenHash`, `getExpiresAt`, `getUsedAt`
- [PasswordResetTokenRepository.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/PasswordResetTokenRepository.java)
- [RefreshTokenGenerator.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/RefreshTokenGenerator.java) — `generateRaw`, `hash`
- [RequestBudget.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/RequestBudget.java) — `consume`, `expire`
- [RsaKeyProvider.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/RsaKeyProvider.java) — `getPrivateKey`, `getPublicKey`
- [SecurityConfig.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/SecurityConfig.java) — `rateLimitRegistration`, `jwtRegistration`, `mfaRegistration`, `filterChain`
- [SessionRepository.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/SessionRepository.java)
- [TotpService.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/TotpService.java) — `generateSecret`, `generateQrCodePng`, `verifyCode`
- [UserSession.java](../backend/src/main/java/kz/shymkent/smartcity/auth/infrastructure/UserSession.java) — `isMfaVerified`, `isActive`, `revoke`, `getId`, `getUserId`, `getRefreshTokenHash`, `getIssuedAt`, `getExpiresAt`, `getRevokedAt`, `getIpAddress`, `getUserAgent`
- [AuthController.java](../backend/src/main/java/kz/shymkent/smartcity/auth/presentation/AuthController.java) — `login`, `register`, `verifyEmail`, `refresh`, `logout`, `enrollMfa`, `verifyMfa`, `requestPasswordReset`, `confirmPasswordReset`, `listSessions`, `revokeSession`
- [AccessTokenResponse.java](../backend/src/main/java/kz/shymkent/smartcity/auth/presentation/dto/AccessTokenResponse.java)
- [LoginRequest.java](../backend/src/main/java/kz/shymkent/smartcity/auth/presentation/dto/LoginRequest.java)
- [LoginResponse.java](../backend/src/main/java/kz/shymkent/smartcity/auth/presentation/dto/LoginResponse.java)
- [MfaEnrollResponse.java](../backend/src/main/java/kz/shymkent/smartcity/auth/presentation/dto/MfaEnrollResponse.java)
- [MfaVerifyRequest.java](../backend/src/main/java/kz/shymkent/smartcity/auth/presentation/dto/MfaVerifyRequest.java)
- [PasswordResetConfirmDto.java](../backend/src/main/java/kz/shymkent/smartcity/auth/presentation/dto/PasswordResetConfirmDto.java)
- [PasswordResetRequestDto.java](../backend/src/main/java/kz/shymkent/smartcity/auth/presentation/dto/PasswordResetRequestDto.java)
- [RegisterRequest.java](../backend/src/main/java/kz/shymkent/smartcity/auth/presentation/dto/RegisterRequest.java)
- [RegisterResponse.java](../backend/src/main/java/kz/shymkent/smartcity/auth/presentation/dto/RegisterResponse.java)
- [SessionResponse.java](../backend/src/main/java/kz/shymkent/smartcity/auth/presentation/dto/SessionResponse.java)

### complaint

- [ComplaintDetail.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/application/ComplaintDetail.java)
- [ComplaintMapPoint.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/application/ComplaintMapPoint.java)
- [ComplaintSummary.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/application/ComplaintSummary.java) — `from`
- [ComplaintVolumeStats.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/application/ComplaintVolumeStats.java)
- [GetComplaintDetailUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/application/GetComplaintDetailUseCase.java) — `byId`, `byReferenceNumber`, `byAnonymousTrackingToken`, `loadEntity`
- [GetComplaintVolumeStatsUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/application/GetComplaintVolumeStatsUseCase.java) — `get`
- [GetComplaintsForMapUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/application/GetComplaintsForMapUseCase.java) — `districtCounts`, `staffPoints`
- [ListComplaintsUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/application/ListComplaintsUseCase.java) — `mine`, `queue`
- [RateComplaintUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/application/RateComplaintUseCase.java) — `rate`
- [SubmitComplaintUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/application/SubmitComplaintUseCase.java) — `submit`
- [UpdateComplaintStatusUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/application/UpdateComplaintStatusUseCase.java) — `updateStatus`, `reassignDepartment`
- [UploadAttachmentUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/application/UploadAttachmentUseCase.java) — `upload`, `afterCompletion`
- [Attachment.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/domain/Attachment.java) — `getId`, `getComplaintId`, `getFileName`, `getContentType`, `getSizeBytes`, `getStorageKey`, `getMalwareScanStatus`, `getUploadedBy`, `getCreatedAt`
- [Complaint.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/domain/Complaint.java) — `changeStatus`, `resolve`, `reject`, `reassignDepartment`, `rate`, `markDuplicateOf`, `getId`, `getReferenceNumber`, `getCitizenId`, `getAnonymousTrackingToken`, `getCategoryId`, `getDepartmentId`, `getDistrictId`, `getTitle`, `getDescription`, `getStatus`, `getGeolocation`, `getAddressText`, `getDuplicateOfId`, `getRating`, `getRatingComment`, `getResolutionNote`, `getSlaDueAt`, `setSlaDueAt`, `getCreatedAt`, `getUpdatedAt`
- [ComplaintStatus.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/domain/ComplaintStatus.java) — `isTerminal`
- [MalwareScanStatus.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/domain/MalwareScanStatus.java)
- [StatusHistoryEntry.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/domain/StatusHistoryEntry.java) — `getId`, `getComplaintId`, `getFromStatus`, `getToStatus`, `getNote`, `getChangedBy`, `getChangedAt`
- [ComplaintCreatedEvent.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/domain/event/ComplaintCreatedEvent.java) — `complaintId`, `referenceNumber`, `title`, `description`, `citizenId`, `categoryId`, `departmentId`, `districtId`
- [ComplaintStatusChangedEvent.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/domain/event/ComplaintStatusChangedEvent.java) — `complaintId`, `referenceNumber`, `citizenId`, `fromStatus`, `toStatus`
- [AttachmentRepository.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/infrastructure/AttachmentRepository.java)
- [ComplaintRepository.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/infrastructure/ComplaintRepository.java)
- [StatusHistoryRepository.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/infrastructure/StatusHistoryRepository.java)
- [ComplaintController.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/presentation/ComplaintController.java) — `submit`, `track`, `trackAnonymous`, `mine`, `queue`, `get`, `updateStatus`, `reassign`, `rate`, `uploadAttachment`, `downloadAttachment`
- [RatingRequest.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/presentation/dto/RatingRequest.java)
- [ReassignDepartmentRequest.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/presentation/dto/ReassignDepartmentRequest.java)
- [SubmitComplaintRequest.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/presentation/dto/SubmitComplaintRequest.java)
- [SubmitComplaintResponse.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/presentation/dto/SubmitComplaintResponse.java) — `from`
- [UpdateStatusRequest.java](../backend/src/main/java/kz/shymkent/smartcity/complaint/presentation/dto/UpdateStatusRequest.java)

### dashboard

- [DashboardSummary.java](../backend/src/main/java/kz/shymkent/smartcity/dashboard/application/DashboardSummary.java)
- [GetDashboardSummaryUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/dashboard/application/GetDashboardSummaryUseCase.java) — `get`
- [DashboardController.java](../backend/src/main/java/kz/shymkent/smartcity/dashboard/presentation/DashboardController.java) — `summary`

### devdata

- [DevComplaintHistorySeeder.java](../backend/src/main/java/kz/shymkent/smartcity/devdata/DevComplaintHistorySeeder.java) — `run`
- [DevStaffAccountSeeder.java](../backend/src/main/java/kz/shymkent/smartcity/devdata/DevStaffAccountSeeder.java) — `run`

### filestorage

- [FileStorageService.java](../backend/src/main/java/kz/shymkent/smartcity/filestorage/application/FileStorageService.java)
- [LocalFileStorageService.java](../backend/src/main/java/kz/shymkent/smartcity/filestorage/infrastructure/LocalFileStorageService.java) — `store`, `retrieve`, `delete`
- [SecureUploadValidator.java](../backend/src/main/java/kz/shymkent/smartcity/filestorage/infrastructure/SecureUploadValidator.java) — `check`

### fleet

- [DeviceCredentialService.java](../backend/src/main/java/kz/shymkent/smartcity/fleet/application/DeviceCredentialService.java) — `provision`, `authorize`
- [GetFleetSnapshotUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/fleet/application/GetFleetSnapshotUseCase.java) — `all`
- [RecordVehiclePositionUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/fleet/application/RecordVehiclePositionUseCase.java) — `record`
- [VehicleSnapshot.java](../backend/src/main/java/kz/shymkent/smartcity/fleet/application/VehicleSnapshot.java)
- [Vehicle.java](../backend/src/main/java/kz/shymkent/smartcity/fleet/domain/Vehicle.java) — `getId`, `getPlateNumber`, `getVehicleType`, `getDepartmentId`, `getStatus`, `getLastPosition`, `getLastSpeedKmh`, `getLastHeadingDegrees`, `getLastRecordedAt`, `getCreatedAt`, `getUpdatedAt`
- [VehiclePosition.java](../backend/src/main/java/kz/shymkent/smartcity/fleet/domain/VehiclePosition.java) — `getId`, `getVehicleId`, `getPosition`, `getSpeedKmh`, `getHeadingDegrees`, `getRecordedAt`
- [VehicleStatus.java](../backend/src/main/java/kz/shymkent/smartcity/fleet/domain/VehicleStatus.java)
- [VehicleType.java](../backend/src/main/java/kz/shymkent/smartcity/fleet/domain/VehicleType.java)
- [DemoTelemetrySimulator.java](../backend/src/main/java/kz/shymkent/smartcity/fleet/infrastructure/DemoTelemetrySimulator.java) — `tick`
- [VehicleCredential.java](../backend/src/main/java/kz/shymkent/smartcity/fleet/infrastructure/VehicleCredential.java) — `getTokenHash`, `rotate`
- [VehicleCredentialRepository.java](../backend/src/main/java/kz/shymkent/smartcity/fleet/infrastructure/VehicleCredentialRepository.java)
- [VehiclePositionRepository.java](../backend/src/main/java/kz/shymkent/smartcity/fleet/infrastructure/VehiclePositionRepository.java)
- [VehicleRepository.java](../backend/src/main/java/kz/shymkent/smartcity/fleet/infrastructure/VehicleRepository.java)
- [FleetController.java](../backend/src/main/java/kz/shymkent/smartcity/fleet/presentation/FleetController.java) — `vehicles`, `recordPosition`, `provisionDevice`, `history`
- [RecordPositionRequest.java](../backend/src/main/java/kz/shymkent/smartcity/fleet/presentation/dto/RecordPositionRequest.java)

### gis

- [GetPublicMapDataUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/gis/application/GetPublicMapDataUseCase.java) — `getMapData`, `getStaffMapData`
- [GisController.java](../backend/src/main/java/kz/shymkent/smartcity/gis/presentation/GisController.java) — `internal`, `map`

### notification

- [SendEmailVerificationMail.java](../backend/src/main/java/kz/shymkent/smartcity/notification/application/SendEmailVerificationMail.java)
- [SendPasswordResetMail.java](../backend/src/main/java/kz/shymkent/smartcity/notification/application/SendPasswordResetMail.java)
- [OutboxDelivery.java](../backend/src/main/java/kz/shymkent/smartcity/notification/infrastructure/OutboxDelivery.java) — `deliver`
- [SlaMailDelivery.java](../backend/src/main/java/kz/shymkent/smartcity/notification/infrastructure/SlaMailDelivery.java) — `deliverNext`
- [SmtpNotificationListener.java](../backend/src/main/java/kz/shymkent/smartcity/notification/infrastructure/SmtpNotificationListener.java) — `onReset`, `onVerifyEmail`, `onStatus`

### opendata

- [DatasetSummary.java](../backend/src/main/java/kz/shymkent/smartcity/opendata/application/DatasetSummary.java) — `from`
- [GetDatasetContentUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/opendata/application/GetDatasetContentUseCase.java) — `content`
- [GetOpenDataCatalogUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/opendata/application/GetOpenDataCatalogUseCase.java) — `list`
- [Dataset.java](../backend/src/main/java/kz/shymkent/smartcity/opendata/domain/Dataset.java) — `getId`, `getSlug`, `getTitle`, `getDescription`, `getCategory`, `getUpdateFrequency`, `getCreatedAt`
- [DatasetRepository.java](../backend/src/main/java/kz/shymkent/smartcity/opendata/infrastructure/DatasetRepository.java)
- [OpenDataController.java](../backend/src/main/java/kz/shymkent/smartcity/opendata/presentation/OpenDataController.java) — `datasets`, `dataset`

### referencedata

- [Category.java](../backend/src/main/java/kz/shymkent/smartcity/referencedata/domain/Category.java) — `getId`, `getCode`, `getDefaultDepartmentId`, `isRequiresGeolocation`, `isArchived`, `getCreatedAt`, `getUpdatedAt`
- [Department.java](../backend/src/main/java/kz/shymkent/smartcity/referencedata/domain/Department.java) — `getId`, `getCode`, `getName`, `getDescription`, `isArchived`, `getCreatedAt`, `getUpdatedAt`
- [District.java](../backend/src/main/java/kz/shymkent/smartcity/referencedata/domain/District.java) — `getId`, `getCode`, `getName`, `getBoundary`, `getCreatedAt`, `getUpdatedAt`
- [MunicipalService.java](../backend/src/main/java/kz/shymkent/smartcity/referencedata/domain/MunicipalService.java) — `getId`, `getDepartmentId`, `getCode`, `getName`, `getDurationMinutes`, `isArchived`, `getCreatedAt`, `getUpdatedAt`
- [CategoryRepository.java](../backend/src/main/java/kz/shymkent/smartcity/referencedata/infrastructure/CategoryRepository.java)
- [DepartmentRepository.java](../backend/src/main/java/kz/shymkent/smartcity/referencedata/infrastructure/DepartmentRepository.java)
- [DistrictRepository.java](../backend/src/main/java/kz/shymkent/smartcity/referencedata/infrastructure/DistrictRepository.java)
- [MunicipalServiceRepository.java](../backend/src/main/java/kz/shymkent/smartcity/referencedata/infrastructure/MunicipalServiceRepository.java)
- [ReferenceDataController.java](../backend/src/main/java/kz/shymkent/smartcity/referencedata/presentation/ReferenceDataController.java) — `departments`, `categories`, `districts`, `services`
- [CategoryResponse.java](../backend/src/main/java/kz/shymkent/smartcity/referencedata/presentation/dto/CategoryResponse.java) — `from`
- [DepartmentResponse.java](../backend/src/main/java/kz/shymkent/smartcity/referencedata/presentation/dto/DepartmentResponse.java) — `from`
- [DistrictResponse.java](../backend/src/main/java/kz/shymkent/smartcity/referencedata/presentation/dto/DistrictResponse.java) — `from`
- [ServiceResponse.java](../backend/src/main/java/kz/shymkent/smartcity/referencedata/presentation/dto/ServiceResponse.java) — `from`

### shared

- [AppAiProperties.java](../backend/src/main/java/kz/shymkent/smartcity/shared/config/AppAiProperties.java) — `getProvider`, `setProvider`, `getApiKey`, `setApiKey`, `getOpenaiApiKey`, `setOpenaiApiKey`, `getOpenaiBaseUrl`, `setOpenaiBaseUrl`, `getAgentName`, `setAgentName`, `getEffectiveApiKey`, `isOpenai`, `isSupportedProvider`, `getGeminiBaseUrl`, `setGeminiBaseUrl`, `getAnthropicBaseUrl`, `setAnthropicBaseUrl`, `getAnthropicVersion`, `setAnthropicVersion`, `getChatModel`, `setChatModel`, `getEmbeddingModel`, `setEmbeddingModel`, `getMaxTokens`, `setMaxTokens`, `getMaxHistoryMessages`, `setMaxHistoryMessages`, `isConfigured`, `isGemini`
- [AppCorsProperties.java](../backend/src/main/java/kz/shymkent/smartcity/shared/config/AppCorsProperties.java) — `getAllowedOrigins`, `setAllowedOrigins`
- [AppFileStorageProperties.java](../backend/src/main/java/kz/shymkent/smartcity/shared/config/AppFileStorageProperties.java) — `getBackend`, `setBackend`, `getLocalRoot`, `setLocalRoot`, `getSignedUrlTtlMinutes`, `setSignedUrlTtlMinutes`
- [AppSecurityProperties.java](../backend/src/main/java/kz/shymkent/smartcity/shared/config/AppSecurityProperties.java) — `getJwt`, `getLockout`, `getPassword`, `getMfa`, `getAccessTokenTtlMinutesStaff`, `setAccessTokenTtlMinutesStaff`, `getAccessTokenTtlHoursCitizen`, `setAccessTokenTtlHoursCitizen`, `getRefreshTokenTtlDays`, `setRefreshTokenTtlDays`, `getPrivateKey`, `setPrivateKey`, `getPublicKey`, `setPublicKey`, `getMaxAttempts`, `setMaxAttempts`, `getWindowMinutes`, `setWindowMinutes`, `getLockoutMinutes`, `setLockoutMinutes`, `getMinLength`, `setMinLength`, `getEncryptionKey`, `setEncryptionKey`, `getIssuer`, `setIssuer`, `getRequiredRoles`, `setRequiredRoles`
- [CorsConfig.java](../backend/src/main/java/kz/shymkent/smartcity/shared/config/CorsConfig.java) — `corsConfigurationSource`
- [JacksonConfig.java](../backend/src/main/java/kz/shymkent/smartcity/shared/config/JacksonConfig.java) — `objectMapper`
- [PageResponse.java](../backend/src/main/java/kz/shymkent/smartcity/shared/dto/PageResponse.java) — `of`
- [AbstractDomainEvent.java](../backend/src/main/java/kz/shymkent/smartcity/shared/event/AbstractDomainEvent.java) — `eventId`, `occurredAt`
- [DomainAuditableEvent.java](../backend/src/main/java/kz/shymkent/smartcity/shared/event/DomainAuditableEvent.java)
- [DomainEvent.java](../backend/src/main/java/kz/shymkent/smartcity/shared/event/DomainEvent.java)
- [DomainEventPublisher.java](../backend/src/main/java/kz/shymkent/smartcity/shared/event/DomainEventPublisher.java)
- [SpringDomainEventPublisher.java](../backend/src/main/java/kz/shymkent/smartcity/shared/event/SpringDomainEventPublisher.java) — `publish`
- [AccountLockedException.java](../backend/src/main/java/kz/shymkent/smartcity/shared/exception/AccountLockedException.java)
- [ApiError.java](../backend/src/main/java/kz/shymkent/smartcity/shared/exception/ApiError.java) — `of`, `validation`
- [ApplicationException.java](../backend/src/main/java/kz/shymkent/smartcity/shared/exception/ApplicationException.java) — `getErrorCode`, `getStatus`
- [ConflictException.java](../backend/src/main/java/kz/shymkent/smartcity/shared/exception/ConflictException.java)
- [ForbiddenException.java](../backend/src/main/java/kz/shymkent/smartcity/shared/exception/ForbiddenException.java)
- [GlobalExceptionHandler.java](../backend/src/main/java/kz/shymkent/smartcity/shared/exception/GlobalExceptionHandler.java) — `handleApplicationException`, `handleValidation`, `handleBadCredentials`, `handleAccessDenied`, `handleUnexpected`
- [ResourceNotFoundException.java](../backend/src/main/java/kz/shymkent/smartcity/shared/exception/ResourceNotFoundException.java)
- [UnauthorizedException.java](../backend/src/main/java/kz/shymkent/smartcity/shared/exception/UnauthorizedException.java)
- [ValidationException.java](../backend/src/main/java/kz/shymkent/smartcity/shared/exception/ValidationException.java)
- [GeoJson.java](../backend/src/main/java/kz/shymkent/smartcity/shared/geo/GeoJson.java) — `fromPoint`, `fromMultiPolygon`, `feature`, `featureCollection`
- [GeoPoints.java](../backend/src/main/java/kz/shymkent/smartcity/shared/geo/GeoPoints.java) — `of`, `latitudeOf`, `longitudeOf`
- [ReferenceCodeGenerator.java](../backend/src/main/java/kz/shymkent/smartcity/shared/infrastructure/ReferenceCodeGenerator.java) — `next`
- [CurrentUser.java](../backend/src/main/java/kz/shymkent/smartcity/shared/security/CurrentUser.java) — `get`, `require`, `requireUserId`
- [DepartmentAccessPolicy.java](../backend/src/main/java/kz/shymkent/smartcity/shared/security/DepartmentAccessPolicy.java) — `requireDepartment`, `requireDepartmentHead`, `requireActiveAssigneeInDepartment`
- [Role.java](../backend/src/main/java/kz/shymkent/smartcity/shared/security/Role.java) — `isStaffRole`
- [UserPrincipal.java](../backend/src/main/java/kz/shymkent/smartcity/shared/security/UserPrincipal.java) — `isMfaPending`, `getUserId`, `getRole`, `requireDepartmentId`, `getDepartmentId`, `getSupplementaryPermissions`, `getAuthorities`, `getPassword`, `getUsername`, `isAccountNonExpired`, `isAccountNonLocked`, `isCredentialsNonExpired`, `isEnabled`
- [Email.java](../backend/src/main/java/kz/shymkent/smartcity/shared/valueobject/Email.java)
- [Language.java](../backend/src/main/java/kz/shymkent/smartcity/shared/valueobject/Language.java) — `fromCode`
- [PhoneNumber.java](../backend/src/main/java/kz/shymkent/smartcity/shared/valueobject/PhoneNumber.java)

### task

- [AddTaskCommentUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/task/application/AddTaskCommentUseCase.java) — `add`
- [AssignTaskUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/task/application/AssignTaskUseCase.java) — `assign`
- [ComplaintCreatedTaskListener.java](../backend/src/main/java/kz/shymkent/smartcity/task/application/ComplaintCreatedTaskListener.java) — `onComplaintCreated`
- [CreateManualTaskUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/task/application/CreateManualTaskUseCase.java) — `create`
- [GetTaskDetailUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/task/application/GetTaskDetailUseCase.java) — `byId`
- [ListTasksUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/task/application/ListTasksUseCase.java) — `mine`, `queue`
- [SlaEscalatedEvent.java](../backend/src/main/java/kz/shymkent/smartcity/task/application/SlaEscalatedEvent.java)
- [SlaEscalationJob.java](../backend/src/main/java/kz/shymkent/smartcity/task/application/SlaEscalationJob.java) — `checkOverdue`
- [TaskDetail.java](../backend/src/main/java/kz/shymkent/smartcity/task/application/TaskDetail.java)
- [TaskSummary.java](../backend/src/main/java/kz/shymkent/smartcity/task/application/TaskSummary.java) — `from`
- [UpdateTaskStatusUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/task/application/UpdateTaskStatusUseCase.java) — `updateStatus`
- [Task.java](../backend/src/main/java/kz/shymkent/smartcity/task/domain/Task.java) — `assign`, `changeStatus`, `getId`, `getComplaintId`, `getTitle`, `getDescription`, `getStatus`, `getAssigneeId`, `getDepartmentId`, `getSlaDueAt`, `setSlaDueAt`, `isSlaPaused`, `getCreatedAt`, `getUpdatedAt`
- [TaskComment.java](../backend/src/main/java/kz/shymkent/smartcity/task/domain/TaskComment.java) — `getId`, `getTaskId`, `getAuthorId`, `getBody`, `isInternal`, `getCreatedAt`
- [TaskStatus.java](../backend/src/main/java/kz/shymkent/smartcity/task/domain/TaskStatus.java)
- [TaskStatusHistoryEntry.java](../backend/src/main/java/kz/shymkent/smartcity/task/domain/TaskStatusHistoryEntry.java) — `getId`, `getTaskId`, `getFromStatus`, `getToStatus`, `getReason`, `getChangedBy`, `getChangedAt`
- [TaskCommentRepository.java](../backend/src/main/java/kz/shymkent/smartcity/task/infrastructure/TaskCommentRepository.java)
- [TaskRepository.java](../backend/src/main/java/kz/shymkent/smartcity/task/infrastructure/TaskRepository.java)
- [TaskStatusHistoryRepository.java](../backend/src/main/java/kz/shymkent/smartcity/task/infrastructure/TaskStatusHistoryRepository.java)
- [TaskController.java](../backend/src/main/java/kz/shymkent/smartcity/task/presentation/TaskController.java) — `create`, `mine`, `queue`, `get`, `assign`, `updateStatus`, `addComment`
- [AddCommentRequest.java](../backend/src/main/java/kz/shymkent/smartcity/task/presentation/dto/AddCommentRequest.java)
- [AssignTaskRequest.java](../backend/src/main/java/kz/shymkent/smartcity/task/presentation/dto/AssignTaskRequest.java)
- [CreateTaskRequest.java](../backend/src/main/java/kz/shymkent/smartcity/task/presentation/dto/CreateTaskRequest.java)
- [UpdateTaskStatusRequest.java](../backend/src/main/java/kz/shymkent/smartcity/task/presentation/dto/UpdateTaskStatusRequest.java)

### user

- [GetCurrentUserProfileUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/user/application/GetCurrentUserProfileUseCase.java) — `get`
- [ListStaffUseCase.java](../backend/src/main/java/kz/shymkent/smartcity/user/application/ListStaffUseCase.java) — `byDepartment`
- [StaffDirectoryEntry.java](../backend/src/main/java/kz/shymkent/smartcity/user/application/StaffDirectoryEntry.java)
- [UserProfile.java](../backend/src/main/java/kz/shymkent/smartcity/user/application/UserProfile.java)
- [Citizen.java](../backend/src/main/java/kz/shymkent/smartcity/user/domain/Citizen.java) — `getUserId`, `getUser`, `getFullName`, `setFullName`, `isNotifyEmail`, `setNotifyEmail`, `isNotifySms`, `setNotifySms`
- [StaffProfile.java](../backend/src/main/java/kz/shymkent/smartcity/user/domain/StaffProfile.java) — `getUserId`, `getUser`, `getFullName`, `getDepartmentId`, `getPosition`, `getInvitedBy`
- [User.java](../backend/src/main/java/kz/shymkent/smartcity/user/domain/User.java) — `isLocked`, `registerFailedLogin`, `registerSuccessfulLogin`, `activate`, `deactivate`, `changePassword`, `setPendingMfaSecret`, `confirmMfaEnrollment`, `getId`, `getEmail`, `getPhone`, `getPasswordHash`, `getUserType`, `getRole`, `getStatus`, `isMfaEnabled`, `getMfaSecret`, `getFailedLoginAttempts`, `getLockedUntil`, `getPreferredLanguage`, `setPreferredLanguage`, `getCreatedAt`, `getUpdatedAt`
- [UserStatus.java](../backend/src/main/java/kz/shymkent/smartcity/user/domain/UserStatus.java)
- [UserType.java](../backend/src/main/java/kz/shymkent/smartcity/user/domain/UserType.java)
- [CitizenRepository.java](../backend/src/main/java/kz/shymkent/smartcity/user/infrastructure/CitizenRepository.java)
- [StaffProfileRepository.java](../backend/src/main/java/kz/shymkent/smartcity/user/infrastructure/StaffProfileRepository.java)
- [UserRepository.java](../backend/src/main/java/kz/shymkent/smartcity/user/infrastructure/UserRepository.java)
- [UserController.java](../backend/src/main/java/kz/shymkent/smartcity/user/presentation/UserController.java) — `me`, `staff`

### Интерфейс

- [App.css](../frontend/src/App.css) — src
- [App.tsx](../frontend/src/App.tsx) — src
- [client.ts](../frontend/src/api/client.ts) — src/api
- [tokenStore.ts](../frontend/src/api/tokenStore.ts) — src/api
- [types.ts](../frontend/src/api/types.ts) — src/api
- [ComingSoon.tsx](../frontend/src/components/ComingSoon.tsx) — src/components
- [LanguageSwitcher.tsx](../frontend/src/components/LanguageSwitcher.tsx) — src/components
- [RouteGuards.tsx](../frontend/src/components/RouteGuards.tsx) — src/components
- [SimpleMap.tsx](../frontend/src/components/SimpleMap.tsx) — src/components
- [Spinner.tsx](../frontend/src/components/Spinner.tsx) — src/components
- [ThemeToggle.tsx](../frontend/src/components/ThemeToggle.tsx) — src/components
- [AdminPage.tsx](../frontend/src/features/admin/AdminPage.tsx) — src/features/admin
- [AssistantPage.tsx](../frontend/src/features/ai-assistant/AssistantPage.tsx) — src/features/ai-assistant
- [aiApi.ts](../frontend/src/features/ai-assistant/aiApi.ts) — src/features/ai-assistant
- [BookAppointmentPage.tsx](../frontend/src/features/appointments/BookAppointmentPage.tsx) — src/features/appointments
- [StaffAppointmentsPage.tsx](../frontend/src/features/appointments/StaffAppointmentsPage.tsx) — src/features/appointments
- [appointmentsApi.ts](../frontend/src/features/appointments/appointmentsApi.ts) — src/features/appointments
- [AuthContext.tsx](../frontend/src/features/auth/AuthContext.tsx) — src/features/auth
- [ForgotPasswordPage.tsx](../frontend/src/features/auth/ForgotPasswordPage.tsx) — src/features/auth
- [LoginPage.tsx](../frontend/src/features/auth/LoginPage.tsx) — src/features/auth
- [MfaSetupPage.tsx](../frontend/src/features/auth/MfaSetupPage.tsx) — src/features/auth
- [RegisterPage.tsx](../frontend/src/features/auth/RegisterPage.tsx) — src/features/auth
- [ResetPasswordPage.tsx](../frontend/src/features/auth/ResetPasswordPage.tsx) — src/features/auth
- [VerifyEmailPage.tsx](../frontend/src/features/auth/VerifyEmailPage.tsx) — src/features/auth
- [authApi.ts](../frontend/src/features/auth/authApi.ts) — src/features/auth
- [authState.ts](../frontend/src/features/auth/authState.ts) — src/features/auth
- [registrationSchema.ts](../frontend/src/features/auth/registrationSchema.ts) — src/features/auth
- [ComplaintQueuePage.tsx](../frontend/src/features/complaints/ComplaintQueuePage.tsx) — src/features/complaints
- [MyComplaintsPage.tsx](../frontend/src/features/complaints/MyComplaintsPage.tsx) — src/features/complaints
- [SubmitComplaintPage.tsx](../frontend/src/features/complaints/SubmitComplaintPage.tsx) — src/features/complaints
- [TrackComplaintPage.tsx](../frontend/src/features/complaints/TrackComplaintPage.tsx) — src/features/complaints
- [complaintsApi.ts](../frontend/src/features/complaints/complaintsApi.ts) — src/features/complaints
- [DashboardPage.tsx](../frontend/src/features/dashboard/DashboardPage.tsx) — src/features/dashboard
- [dashboardApi.ts](../frontend/src/features/dashboard/dashboardApi.ts) — src/features/dashboard
- [FleetMapPage.tsx](../frontend/src/features/fleet/FleetMapPage.tsx) — src/features/fleet
- [fleetApi.ts](../frontend/src/features/fleet/fleetApi.ts) — src/features/fleet
- [MapPage.tsx](../frontend/src/features/map/MapPage.tsx) — src/features/map
- [mapApi.ts](../frontend/src/features/map/mapApi.ts) — src/features/map
- [OpenDataPage.tsx](../frontend/src/features/opendata/OpenDataPage.tsx) — src/features/opendata
- [opendataApi.ts](../frontend/src/features/opendata/opendataApi.ts) — src/features/opendata
- [HomePage.tsx](../frontend/src/features/profile/HomePage.tsx) — src/features/profile
- [ProfilePage.tsx](../frontend/src/features/profile/ProfilePage.tsx) — src/features/profile
- [referenceDataApi.ts](../frontend/src/features/referencedata/referenceDataApi.ts) — src/features/referencedata
- [TaskQueuePage.tsx](../frontend/src/features/tasks/TaskQueuePage.tsx) — src/features/tasks
- [tasksApi.ts](../frontend/src/features/tasks/tasksApi.ts) — src/features/tasks
- [ThemeContext.tsx](../frontend/src/features/theme/ThemeContext.tsx) — src/features/theme
- [themeState.ts](../frontend/src/features/theme/themeState.ts) — src/features/theme
- [index.ts](../frontend/src/i18n/index.ts) — src/i18n
- [en.json](../frontend/src/i18n/locales/en.json) — src/i18n/locales
- [kk.json](../frontend/src/i18n/locales/kk.json) — src/i18n/locales
- [ru.json](../frontend/src/i18n/locales/ru.json) — src/i18n/locales
- [index.css](../frontend/src/index.css) — src
- [CitizenLayout.tsx](../frontend/src/layouts/CitizenLayout.tsx) — src/layouts
- [StaffLayout.tsx](../frontend/src/layouts/StaffLayout.tsx) — src/layouts
- [main.tsx](../frontend/src/main.tsx) — src
- [AppRoutes.tsx](../frontend/src/routes/AppRoutes.tsx) — src/routes
- [statusLabels.ts](../frontend/src/shared/statusLabels.ts) — src/shared
- [global.css](../frontend/src/styles/global.css) — src/styles
- [theme.css](../frontend/src/styles/theme.css) — src/styles

### Миграции

- [V1__init_identity_org.sql](../backend/src/main/resources/db/migration/V1__init_identity_org.sql)
- [V2__init_complaint_task.sql](../backend/src/main/resources/db/migration/V2__init_complaint_task.sql)
- [V3__init_appt_ai_gis.sql](../backend/src/main/resources/db/migration/V3__init_appt_ai_gis.sql)
- [V4__init_notify_audit_config.sql](../backend/src/main/resources/db/migration/V4__init_notify_audit_config.sql)
- [V5__add_indexes.sql](../backend/src/main/resources/db/migration/V5__add_indexes.sql)
- [V6__seed_config.sql](../backend/src/main/resources/db/migration/V6__seed_config.sql)
- [V7__seed_reference_data.sql](../backend/src/main/resources/db/migration/V7__seed_reference_data.sql)
- [V8__mini_projects_fleet_opendata_kb.sql](../backend/src/main/resources/db/migration/V8__mini_projects_fleet_opendata_kb.sql)
- [V9__secure_ai_sessions.sql](../backend/src/main/resources/db/migration/V9__secure_ai_sessions.sql)
- [V10__vehicle_device_tokens.sql](../backend/src/main/resources/db/migration/V10__vehicle_device_tokens.sql)
- [V11__least_privilege_and_fleet.sql](../backend/src/main/resources/db/migration/V11__least_privilege_and_fleet.sql)
- [V12__email_verification.sql](../backend/src/main/resources/db/migration/V12__email_verification.sql)
- [V13__sla_escalation.sql](../backend/src/main/resources/db/migration/V13__sla_escalation.sql)
- [V14__serialize_booking_limit.sql](../backend/src/main/resources/db/migration/V14__serialize_booking_limit.sql)
- [V15__sla_mail.sql](../backend/src/main/resources/db/migration/V15__sla_mail.sql)
- [V16__map_viewport_index.sql](../backend/src/main/resources/db/migration/V16__map_viewport_index.sql)
- [V17__mail_outbox.sql](../backend/src/main/resources/db/migration/V17__mail_outbox.sql)
- [V18__shared_request_budget.sql](../backend/src/main/resources/db/migration/V18__shared_request_budget.sql)
- [V19__session_mfa_verification.sql](../backend/src/main/resources/db/migration/V19__session_mfa_verification.sql)
- [V20__education_category.sql](../backend/src/main/resources/db/migration/V20__education_category.sql)
