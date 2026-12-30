package uz.akhu.phone.mod.ui;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** The languages of the phone. English texts are the keys, so a missing translation simply stays English. */
final class Words {
   static final String[][] LANGUAGES = new String[][]{{"en", "English"}, {"uz", "O'zbekcha"}, {"ru", "Русский"}};
   /** English, Uzbek, Russian. */
   static final String[][] TEXTS = new String[][]{
      {"wants to be your friend", "siz bilan do'st bo'lmoqchi", "хочет дружить с вами"},
      {"is your friend now", "endi sizning do'stingiz", "теперь ваш друг"},
      {"friend", "do'st", "друг"},
      {"blocked", "bloklangan", "заблокирован"},
      {"Profile", "Profil", "Профиль"},
      {"Message", "Xabar yozish", "Написать"},
      {"Add friend", "Do'stlikka taklif qilish", "Добавить в друзья"},
      {"Accept friend request", "Taklifni qabul qilish", "Принять заявку"},
      {"Request sent. Click to take it back", "Taklif yuborildi. Qaytarish uchun bosing", "Заявка отправлена. Нажмите, чтобы отменить"},
      {"Remove friend", "Do'stlikdan chiqarish", "Удалить из друзей"},
      {"Block", "Bloklash", "Заблокировать"},
      {"Unblock", "Blokdan chiqarish", "Разблокировать"},
      {"Privacy", "Maxfiylik", "Приватность"},
      {"Only friends", "Faqat do'stlar", "Только друзья"},
      {"Others cannot write or call", "Boshqalar yoza va qo'ng'iroq qila olmaydi", "Другие не могут писать и звонить"},
      {"Hide \"Seen\"", "\"Ko'rildi\"ni yashirish", "Скрыть «Прочитано»"},
      {"Nobody sees when you read", "O'qiganingizni hech kim ko'rmaydi", "Никто не видит, что вы прочитали"},
      {"Normal", "Oddiy", "Обычный"},
      {"Vivid", "Yorqin", "Яркий"},
      {"Warm", "Iliq", "Тёплый"},
      {"Cold", "Sovuq", "Холодный"},
      {"Old photo look", "Eski surat", "Старое фото"},
      {"Black and white", "Oq-qora", "Чёрно-белый"},
      {"Night", "Tun", "Ночь"},
      {"Save", "Saqlash", "Сохранить"},
      {"Saved in the screenshots folder.", "Screenshots papkasiga saqlandi.", "Сохранено в папке screenshots."},
      {"The photo cannot be saved.", "Rasmni saqlab bo'lmadi.", "Не удалось сохранить фото."},
      {"This player is not known.", "Bu o'yinchi topilmadi.", "Этот игрок неизвестен."},
      {"This request is gone.", "Bu taklif endi yo'q.", "Этой заявки больше нет."},
      {"This message is gone.", "Bu xabar endi yo'q.", "Этого сообщения больше нет."},
      {"The photo cannot be deleted.", "Rasmni o'chirib bo'lmadi.", "Не удалось удалить фото."},
      {"Video", "Video", "Видео"},
      {"Calls", "Qo'ng'iroqlar", "Звонки"},
      {"Game sounds in calls", "Qo'ng'iroqda o'yin tovushlari", "Звуки игры в звонках"},
      {"Hear what happens around your friend", "Do'stingiz atrofidagi tovushlarni eshiting", "Слышно, что происходит у друга"},
      {"Speaker or headphones", "Karnay yoki quloqchin", "Динамик или наушники"},
      {"No speaker found", "Karnay topilmadi", "Динамик не найден"},
      {"The phone turns in the camera, in photos and in calls.", "Telefon kamera, rasm va qo'ng'iroqda aylanadi.", "Телефон поворачивается в камере, фото и звонках."},
      {"Video sent to %s", "Video yuborildi: %s", "Видео отправлено: %s"},
      {"Voice message", "Ovozli xabar", "Голосовое сообщение"},
      {"Recording...", "Yozilmoqda...", "Запись..."},
      {"Not during a call.", "Qo'ng'iroq paytida bo'lmaydi.", "Не во время звонка."},
      {"Too short, or no sound from the microphone.", "Juda qisqa yoki mikrofondan ovoz yo'q.", "Слишком коротко или нет звука с микрофона."},
      {"The recording did not work.", "Yozib bo'lmadi.", "Запись не получилась."},
      {"This recording cannot be played.", "Bu yozuvni ijro etib bo'lmaydi.", "Эту запись нельзя воспроизвести."},
      {"Join a world to use the camera.", "Kamera uchun biror dunyoga kiring.", "Зайдите в мир, чтобы включить камеру."},
      {"New game", "Yangi o'yin", "Новая игра"},
      {"Accept", "Qabul qilish", "Принять"},
      {"Back to the call", "Qo'ng'iroqqa qaytish", "Вернуться к звонку"},
      {"Banners are off", "Bildirishnomalar o'chirildi", "Уведомления выключены"},
      {"Banners are on", "Bildirishnomalar yoqildi", "Уведомления включены"},
      {"Block letters", "Blokli harflar", "Блочные буквы"},
      {"Calculator", "Kalkulyator", "Калькулятор"},
      {"Shulkers", "Shalker", "Шалкеры"},
      {"Stacks", "Stak", "Стаки"},
      {"Items", "Dona", "Предметы"},
      {"Call", "Qo'ng'iroq", "Звонок"},
      {"Call ended", "Qo'ng'iroq tugadi", "Звонок завершён"},
      {"Calling", "Chaqirilmoqda", "Вызов"},
      {"Calling %s", "%s chaqirilmoqda", "Звоним %s"},
      {"Camera is off", "Kamera o'chiq", "Камера выключена"},
      {"Camera", "Kamera", "Камера"},
      {"Camera: game view", "Kamera: o'yin ko'rinishi", "Камера: вид игры"},
      {"Camera: selfie", "Kamera: selfi", "Камера: селфи"},
      {"Camera: webcam", "Kamera: veb-kamera", "Камера: веб-камера"},
      {"Cancelled", "Bekor qilindi", "Отменён"},
      {"Case", "G'ilof", "Чехол"},
      {"Click again to send where you are to %s.", "%s joylashuvingizni olishi uchun yana bosing.", "Нажмите ещё раз, чтобы отправить место: %s."},
      {"Click the pen to write to someone.", "Yozish uchun qalamni bosing.", "Нажмите на карандаш, чтобы написать."},
      {"Click to open", "Ochish uchun bosing", "Нажмите, чтобы открыть"},
      {"Connecting...", "Ulanmoqda...", "Подключение..."},
      {"Decline", "Rad etish", "Отклонить"},
      {"Declined", "Rad etildi", "Отклонён"},
      {"Declined call", "Rad etilgan qo'ng'iroq", "Отклонённый звонок"},
      {"Delete", "O'chirish", "Удалить"},
      {"Game view", "O'yin", "Игра"},
      {"Hang up your call with %s first.", "Avval %s bilan qo'ng'iroqni tugating.", "Сначала завершите звонок с %s."},
      {"Letters like in the game", "Harflar o'yindagidek", "Буквы как в игре"},
      {"Letters", "Harflar", "Буквы"},
      {"Loading…", "Yuklanmoqda…", "Загрузка…"},
      {"Maybe not sent. Look at the chat before you send it again.", "Yuborilmagan bo'lishi mumkin. Avval chatni tekshiring.", "Возможно, не отправлено. Сначала проверьте чат."},
      {"Messages", "Xabarlar", "Сообщения"},
      {"Microphone", "Mikrofon", "Микрофон"},
      {"Missed call", "O'tkazib yuborilgan qo'ng'iroq", "Пропущенный звонок"},
      {"New wallpaper", "Yangi fon rasmi", "Новые обои"},
      {"No answer", "Javob yo'q", "Нет ответа"},
      {"No banners for new messages", "Yangi xabarlar haqida bildirishnoma yo'q", "Без уведомлений о сообщениях"},
      {"No connection to AKHU SMP. Trying again.", "AKHU SMP bilan aloqa yo'q. Qayta urinilmoqda.", "Нет связи с AKHU SMP. Пробуем снова."},
      {"No messages yet", "Hali xabar yo'q", "Сообщений пока нет"},
      {"No microphone found", "Mikrofon topilmadi", "Микрофон не найден"},
      {"No photos yet", "Hali rasm yo'q", "Фото пока нет"},
      {"Nobody found", "Hech kim topilmadi", "Никто не найден"},
      {"Nobody here yet", "Hali hech kim yo'q", "Пока никого нет"},
      {"Notes", "Eslatmalar", "Заметки"},
      {"Old photo", "Eski rasm", "Старое фото"},
      {"Other players appear here.", "Boshqa o'yinchilar shu yerda chiqadi.", "Здесь появятся другие игроки."},
      {"People", "Odamlar", "Люди"},
      {"Small phone on the right", "Kichik telefon o'ngda", "Маленький телефон справа"},
      {"So it does not cover the chat", "Chatni to'sib qo'ymaydi", "Чтобы не закрывал чат"},
      {"Phone sounds", "Telefon tovushlari", "Звуки телефона"},
      {"Photo sent to %s", "Rasm yuborildi: %s", "Фото отправлено: %s"},
      {"Photo", "Rasm", "Фото"},
      {"Photos", "Rasmlar", "Фото"},
      {"Quiet", "Jim rejim", "Тихий режим"},
      {"Really?", "Rostdanmi?", "Точно?"},
      {"Ringing, keys and new messages", "Qo'ng'iroq, tugmalar va yangi xabarlar", "Звонок, кнопки и сообщения"},
      {"Say hello to %s", "%s bilan salomlashing", "Поздоровайтесь: %s"},
      {"Search", "Qidirish", "Поиск"},
      {"Seen", "Ko'rildi", "Прочитано"},
      {"Selfie", "Selfi", "Селфи"},
      {"Send a photo", "Rasm yuborish", "Отправить фото"},
      {"Send to", "Kimga yuborish", "Кому отправить"},
      {"Send", "Yuborish", "Отправить"},
      {"Settings", "Sozlamalar", "Настройки"},
      {"Signed in as %s", "Hisob: %s", "Вы вошли как %s"},
      {"Slow down a little.", "Biroz sekinroq.", "Чуть помедленнее."},
      {"Smooth camera", "Silliq kamera", "Плавная камера"},
      {"Sound", "Ovoz", "Звук"},
      {"Standard", "Standart", "Стандартный"},
      {"Take one with the camera.", "Kamera bilan suratga oling.", "Сделайте снимок камерой."},
      {"Text Message", "Xabar", "Сообщение"},
      {"The phone did not understand that.", "Telefon buni tushunmadi.", "Телефон этого не понял."},
      {"The photo did not work.", "Rasm olinmadi.", "Фото не получилось."},
      {"This needs a newer server.", "Buning uchun serverni yangilash kerak.", "Нужна новая версия сервера."},
      {"This photo cannot be sent.", "Bu rasmni yuborib bo'lmaydi.", "Это фото нельзя отправить."},
      {"This photo is gone.", "Bu rasm endi yo'q.", "Этого фото больше нет."},
      {"Today", "Bugun", "Сегодня"},
      {"Too long. %s letters at most.", "Juda uzun. Ko'pi bilan %s ta belgi.", "Слишком длинно. Не больше %s знаков."},
      {"Try another name.", "Boshqa ism bilan urinib ko'ring.", "Попробуйте другое имя."},
      {"Up to 60 fps. Turn off if chunks lag", "60 fps gacha. Qotsa, o'chiring", "До 60 fps. Выключите, если лагает"},
      {"Use your own photo", "O'z rasmingizni qo'ying", "Поставьте своё фото"},
      {"Video call", "Video qo'ng'iroq", "Видеозвонок"},
      {"Voice call", "Ovozli qo'ng'iroq", "Аудиозвонок"},
      {"Volume %s", "Ovoz %s", "Громкость %s"},
      {"Wallpaper", "Fon rasmi", "Обои"},
      {"Webcam", "Veb-kamera", "Веб-камера"},
      {"Yesterday", "Kecha", "Вчера"},
      {"You are not in this group any more.", "Siz endi bu guruhda emassiz.", "Вы больше не в этой группе."},
      {"You: ", "Siz: ", "Вы: "},
      {"Your own photo", "O'z rasmingiz", "Ваше фото"},
      {"%s is muted", "%s mikrofoni o'chiq", "%s без звука"},
      {"%s is typing...", "%s yozmoqda...", "%s печатает..."},
      {"%s to answer", "javob berish: %s", "ответить: %s"},
      {"mute", "ovozsiz", "без звука"},
      {"speaker", "karnay", "динамик"},
      {"camera", "kamera", "камера"},
      {"flip", "almashtirish", "сменить"},
      {"message", "xabar", "чат"},
      {"end", "tugatish", "завершить"},
      {"online", "onlayn", "в сети"},
      {"offline", "oflayn", "не в сети"},
      {"owner", "egasi", "владелец"},
      {"Calls work on AKHU SMP only.", "Qo'ng'iroqlar faqat AKHU SMP da ishlaydi.", "Звонки работают только на AKHU SMP."},
      {"Photos work on AKHU SMP only.", "Rasmlar faqat AKHU SMP da ishlaydi.", "Фото работают только на AKHU SMP."},
      {"This works on AKHU SMP only.", "Bu faqat AKHU SMP da ishlaydi.", "Это работает только на AKHU SMP."},
      {"Join AKHU SMP once with this mod, then your phone works everywhere.", "AKHU SMP ga bir marta kiring, keyin telefon hamma joyda ishlaydi.", "Зайдите один раз на AKHU SMP, и телефон заработает везде."},
      {"Recents", "Qo'ng'iroqlar", "Недавние"},
      {"No calls yet", "Hali qo'ng'iroq yo'q", "Звонков пока нет"},
      {"No calls here", "Bu yerda qo'ng'iroq yo'q", "Здесь звонков нет"},
      {"Your calls appear here.", "Qo'ng'iroqlaringiz shu yerda chiqadi.", "Здесь появятся ваши звонки."},
      {"You called, %s", "Siz chaqirdingiz, %s", "Исходящий, %s"},
      {"Called you, %s", "Sizni chaqirdi, %s", "Входящий, %s"},
      {"No more text", "Boshqa matn yo'q", "Больше нет текста"},
      {"No notes yet", "Hali eslatma yo'q", "Заметок пока нет"},
      {"Click the pen to write one.", "Yozish uchun qalamni bosing.", "Нажмите на карандаш."},
      {"You have 20 notes. Delete one first.", "Sizda 20 ta eslatma bor. Avval birini o'chiring.", "У вас 20 заметок. Сначала удалите одну."},
      {"Write something", "Biror narsa yozing", "Напишите что-нибудь"},
      {"Note", "Eslatma", "Заметка"},
      {"Click again to delete this note.", "O'chirish uchun yana bosing.", "Нажмите ещё раз, чтобы удалить."},
      {"Pin to the top", "Tepaga qadash", "Закрепить сверху"},
      {"Pinned to the top", "Tepaga qadalgan", "Закреплён сверху"},
      {"Members: %s", "A'zolar: %s", "Участники: %s"},
      {"Sending the video...", "Video yuborilmoqda...", "Видео отправляется..."},
      {"Updates", "Yangilanishlar", "Обновления"},
      {"Update by itself", "O'zi yangilanadi", "Обновлять самому"},
      {"New versions come when you restart", "Yangi versiya qayta kirganda keladi", "Новая версия придёт после перезапуска"},
      {"Restart Minecraft to get the new version", "Yangi versiya uchun Minecraftni qayta oching", "Перезапустите Minecraft для новой версии"},
      {"Games", "O'yinlar", "Игры"},
      {"Flappy Bee", "Uchqur ari", "Пчёлка"},
      {"Slime Jump", "Sakrovchi slaym", "Прыгучий слайм"},
      {"Creeper Mines", "Kriper maydoni", "Криперы-мины"},
      {"Brick Breaker", "G'isht buzar", "Кирпичи"},
      {"Pause", "Pauza", "Пауза"},
      {"You won", "Yutdingiz", "Победа"},
      {"Next", "Keyingi", "Далее"},
      {"Hold", "Zaxira", "Запас"},
      {"Level", "Bosqich", "Уровень"},
      {"Lines", "Qatorlar", "Ряды"},
      {"Level %s", "%s-bosqich", "Уровень %s"},
      {"Dig", "Qazish", "Копать"},
      {"Flag", "Bayroq", "Флажок"},
      {"%s creepers left. Space changes the tool.", "%s ta kriper qoldi. Bo'sh joy tugmasi asbobni almashtiradi.", "Осталось криперов: %s. Пробел меняет инструмент."},
      {"Click to shoot", "Otish uchun bosing", "Нажмите, чтобы запустить"},
      {"Arrows move and turn, Space drops", "Strelkalar suradi va buradi, bo'sh joy tushiradi", "Стрелки двигают и крутят, пробел бросает"},
      {"Click or press Space to fly", "Uchish uchun bosing yoki bo'sh joy tugmasi", "Нажмите мышь или пробел, чтобы лететь"},
      {"Steer with the mouse or the arrows", "Sichqoncha yoki strelkalar bilan boshqaring", "Управляйте мышью или стрелками"},
      {"Find every creeper without clicking on one", "Kriperni bosmasdan hammasini toping", "Найдите всех криперов и не нажмите на них"},
      {"Move the mouse, click to shoot", "Sichqonchani suring, otish uchun bosing", "Двигайте мышь, нажмите для запуска"},
      {"Snake", "Ilon", "Змейка"},
      {"Blocks", "Bloklar", "Блоки"},
      {"Score %s", "Ochko %s", "Очки %s"},
      {"Best %s", "Rekord %s", "Рекорд %s"},
      {"Game over", "O'yin tugadi", "Игра окончена"},
      {"Click to play", "O'ynash uchun bosing", "Нажмите, чтобы играть"},
      {"Click to play again", "Yana o'ynash uchun bosing", "Нажмите, чтобы сыграть ещё"},
      {"Arrow keys, or drag with the mouse", "Strelkalar yoki sichqonchani torting", "Стрелки или тяните мышью"},
      {"Click again to start a new game.", "Yangi o'yin uchun yana bosing.", "Нажмите ещё раз для новой игры."},
      {"New group", "Yangi guruh", "Новая группа"},
      {"Group", "Guruh", "Группа"},
      {"Name of the group", "Guruh nomi", "Название группы"},
      {"Choose players", "O'yinchilarni tanlang", "Выберите игроков"},
      {"Make group with %s", "Guruh yaratish: %s", "Создать группу: %s"},
      {"Give the group a name.", "Guruhga nom bering.", "Дайте группе название."},
      {"The group needs a name.", "Guruhga nom kerak.", "Группе нужно название."},
      {"Choose at least one player.", "Kamida bitta o'yinchini tanlang.", "Выберите хотя бы одного игрока."},
      {"A group has 20 members at most.", "Guruhda ko'pi bilan 20 kishi bo'ladi.", "В группе не больше 20 человек."},
      {"You have 10 groups already.", "Sizda allaqachon 10 ta guruh bor.", "У вас уже 10 групп."},
      {"Add players", "O'yinchi qo'shish", "Добавить игроков"},
      {"Leave group", "Guruhdan chiqish", "Выйти из группы"},
      {"Click again to leave", "Chiqish uchun yana bosing", "Нажмите ещё раз, чтобы выйти"},
      {"Click again to remove %s.", "%s ni chiqarish uchun yana bosing.", "Нажмите ещё раз, чтобы убрать: %s."},
      {"Everybody is in", "Hamma guruhda", "Все уже в группе"},
      {"There is nobody left to add.", "Qo'shadigan odam qolmadi.", "Больше некого добавить."},
      {"Clock", "Soat", "Часы"},
      {"Stopwatch", "Sekundomer", "Секундомер"},
      {"Timer", "Taymer", "Таймер"},
      {"Start", "Boshlash", "Старт"},
      {"Stop", "To'xtatish", "Стоп"},
      {"Reset", "Tozalash", "Сброс"},
      {"Time is up", "Vaqt tugadi", "Время вышло"},
      {"Set a time first.", "Avval vaqtni qo'ying.", "Сначала задайте время."},
      {"Look", "Ko'rinish", "Вид"},
      {"Dark mode", "Tungi rejim", "Тёмная тема"},
      {"Easier on the eyes at night", "Kechasi ko'zga yengil", "Легче для глаз ночью"},
      {"Language", "Til", "Язык"},
      {"Click again to delete this message.", "Xabarni o'chirish uchun yana bosing.", "Нажмите ещё раз, чтобы удалить."},
      {"New message", "Yangi xabar", "Новое сообщение"},
      {"More", "Yana", "Ещё"},
      {"Cancel", "Bekor qilish", "Отмена"},
      {"Smiles", "Smayllar", "Смайлы"},
      {"Send where I am", "Joylashuvni yuborish", "Отправить место"},
      {"Turn the phone", "Telefonni burish", "Повернуть телефон"},
      {"Grid", "To'r", "Сетка"},
      {"Filters", "Filtrlar", "Фильтры"},
      {"Other camera", "Boshqa kamera", "Другая камера"},
      {"Volume", "Ovoz", "Громкость"},
      {"Closer", "Yaqinroq", "Ближе"},
      {"Farther", "Uzoqroq", "Дальше"},
      {"Where I am", "Men qayerdaman", "Где я"},
      {"Friends", "Do'stlar", "Друзья"},
      {"Remove from the group", "Guruhdan chiqarish", "Убрать из группы"},
      {"Forwarded", "Yuborildi", "Переслано"},
      {"Forwarded message", "Yo'naltirilgan xabar", "Пересланное сообщение"},
      {"Deleted message", "O'chirilgan xabar", "Удалённое сообщение"},
      {"Reply", "Javob berish", "Ответить"},
      {"Reply to %s", "Javob: %s", "Ответ: %s"},
      {"Forward", "Boshqaga yuborish", "Переслать"},
      {"Sent", "Yuborildi", "Отправлено"},
      {"Send to a chat", "Chatga yuborish", "Отправить в чат"},
      {"Click to choose a place", "Joyni tanlash uchun bosing", "Нажмите, чтобы выбрать место"},
      {"There is no death point.", "O'lim joyi yo'q.", "Места смерти нет."},
      {"You are in another world now.", "Siz endi boshqa dunyodasiz.", "Вы уже в другом мире."},
      {"Forward to", "Kimga yuborish", "Кому переслать"},
      {"Delete for everybody", "Hammada o'chirish", "Удалить у всех"},
      {"Search in this chat", "Shu chatda qidirish", "Поиск в этом чате"},
      {"Write a word or a part of it.", "So'z yoki uning bir qismini yozing.", "Напишите слово или его часть."},
      {"Looking through older messages…", "Eski xabarlar qidirilmoqda…", "Ищем в старых сообщениях…"},
      {"Nothing found", "Hech narsa topilmadi", "Ничего не найдено"},
      {"Try another word.", "Boshqa so'z bilan urinib ko'ring.", "Попробуйте другое слово."},
      {"Map", "Xarita", "Карта"},
      {"Join a world to see the map.", "Xarita uchun biror dunyoga kiring.", "Зайдите в мир, чтобы увидеть карту."},
      {"You died here", "Siz shu yerda o'ldingiz", "Вы погибли здесь"},
      {"Death point", "O'lim joyi", "Место смерти"},
      {"%s blocks", "%s blok", "блоков: %s"},
      {"No world", "Dunyo yo'q", "Нет мира"},
      {"Overworld", "Oddiy dunyo", "Верхний мир"},
      {"Nether", "Nether", "Незер"},
      {"The End", "End", "Энд"},
      {"Friends see where I am", "Do'stlar joyimni ko'radi", "Друзья видят, где я"},
      {"Your friends see you on their map", "Do'stlaringiz sizni xaritada ko'radi", "Друзья видят вас на своей карте"},
      {"Off: nobody sees you", "O'chiq: sizni hech kim ko'rmaydi", "Выключено: вас никто не видит"},
      {"News", "Yangiliklar", "Новости"},
      {"Server news", "Server yangiliklari", "Новости сервера"},
      {"No news yet", "Hali yangilik yo'q", "Новостей пока нет"},
      {"What the server has to say appears here.", "Server yangiliklari shu yerda chiqadi.", "Здесь появятся новости сервера."},
      {"Write news", "Yangilik yozish", "Написать новость"},
      {"Title, and the news below it", "Sarlavha, pastida yangilik", "Заголовок, ниже новость"},
      {"Show to everybody", "Hammaga ko'rsatish", "Показать всем"},
      {"The first line is the title. %s letters at most.", "Birinchi qator sarlavha. Ko'pi bilan %s ta belgi.", "Первая строка — заголовок. Не больше %s знаков."},
      {"The news is out.", "Yangilik chiqdi.", "Новость опубликована."},
      {"Write something first.", "Avval biror narsa yozing.", "Сначала напишите что-нибудь."},
      {"Click again to delete this.", "O'chirish uchun yana bosing.", "Нажмите ещё раз, чтобы удалить."},
      {"Report", "Murojaat", "Обращение"},
      {"Reports", "Murojaatlar", "Обращения"},
      {"Report a problem", "Muammo haqida yozish", "Сообщить о проблеме"},
      {"What went wrong?", "Nima bo'ldi?", "Что случилось?"},
      {"Check the report", "Tekshiring", "Проверьте"},
      {"Only this is sent. Operators of the server can read it.", "Faqat shu yuboriladi. Uni server operatorlari o'qiydi.", "Отправится только это. Прочитать могут операторы сервера."},
      {"Copy", "Nusxalash", "Копировать"},
      {"Copied", "Nusxalandi", "Скопировано"},
      {"Thank you. The report is sent.", "Rahmat. Yuborildi.", "Спасибо. Отправлено."},
      {"A player reported a problem", "O'yinchi muammo haqida yozdi", "Игрок сообщил о проблеме"},
      {"No reports", "Murojaat yo'q", "Обращений нет"},
      {"Problems that players report appear here.", "O'yinchilar yozgan muammolar shu yerda.", "Здесь появятся сообщения игроков."},
      {"This report is gone.", "Bu murojaat endi yo'q.", "Этого обращения больше нет."},
      {"There are too many reports already.", "Murojaatlar juda ko'p.", "Обращений уже слишком много."},
      {"You sent a few reports already. Wait a little.", "Siz bir nechta yubordingiz. Biroz kuting.", "Вы уже отправили несколько. Подождите немного."},
      {"Only operators can do this.", "Buni faqat operatorlar qila oladi.", "Это могут только операторы."},
      {"This could not be saved.", "Saqlab bo'lmadi.", "Не удалось сохранить."},
      {"Ringing tone", "Rington", "Рингтон"},
      {"For all calls", "Hamma qo'ng'iroqlar uchun", "Для всех звонков"},
      {"When %s calls", "%s qo'ng'iroq qilganda", "Когда звонит %s"},
      {"As for everybody", "Hammadagidek", "Как у всех"},
      {"The sounds of the phone are off now.", "Telefon tovushlari hozir o'chiq.", "Звуки телефона сейчас выключены."},
      {"Bell", "Qo'ng'iroqcha", "Колокольчик"},
      {"Chime", "Jarang", "Перезвон"},
      {"Harp", "Arfa", "Арфа"},
      {"Pling", "Pling", "Плинь"},
      {"Retro", "Retro", "Ретро"},
      {"Xylophone", "Ksilofon", "Ксилофон"},
      {"Flute", "Nay", "Флейта"},
      {"Banjo", "Banjo", "Банджо"},
      {"No new messages", "Yangi xabar yo'q", "Новых сообщений нет"},
      {"New messages: %s", "Yangi xabarlar: %s", "Новых сообщений: %s"}
   };
   /** Sentences of the server that carry a name. */
   static final String[][] SENTENCES = new String[][]{
      {"%s takes calls and messages from friends only.", "%s faqat do'stlaridan qo'ng'iroq va xabar qabul qiladi.", "%s принимает звонки и сообщения только от друзей."},
      {"%s is your friend already.", "%s allaqachon do'stingiz.", "%s уже ваш друг."},
      {"%s has too many friend requests.", "%s da takliflar juda ko'p.", "У %s слишком много заявок."},
      {"%s is not online.", "%s onlayn emas.", "%s не в сети."},
      {"%s is in another call.", "%s boshqa qo'ng'iroqda.", "%s уже разговаривает."},
      {"%s has no phone with them.", "%s da telefon yo'q.", "У %s нет телефона."},
      {"%s does not take calls or messages from you.", "%s sizdan qo'ng'iroq va xabar qabul qilmaydi.", "%s не принимает ваши звонки и сообщения."},
      {"%s is in the group already.", "%s allaqachon guruhda.", "%s уже в группе."},
      {"%s made the group", "%s guruh yaratdi", "%s: группа создана"},
      {"%s was removed", "%s guruhdan chiqarildi", "%s: удаление из группы"},
      {"%s left", "%s guruhdan chiqdi", "%s: выход из группы"}
   };
   private static final Map<String, String[]> BY_ENGLISH = new HashMap<>();
   private static int language;

   static {
      for (String[] text : TEXTS) {
         BY_ENGLISH.put(text[0], text);
      }
   }

   private Words() {
   }

   /** The language of the computer when the phone speaks it, else English. */
   static String standard() {
      String system = Locale.getDefault().getLanguage();
      return system.equals("uz") || system.equals("ru") ? system : "en";
   }

   static boolean use(String code) {
      int next = code.equals("uz") ? 1 : (code.equals("ru") ? 2 : 0);
      boolean changed = next != language;
      language = next;
      return changed;
   }

   static Locale locale() {
      return language == 1 ? Locale.forLanguageTag("uz-Latn-UZ") : (language == 2 ? Locale.forLanguageTag("ru-RU") : Locale.ENGLISH);
   }

   static String of(String english) {
      String[] text = language == 0 ? null : BY_ENGLISH.get(english);
      return text == null ? english : text[language];
   }

   static String of(String english, Object... with) {
      return of(english).formatted(with);
   }

   /** The last line of a chat. Players wrote most of these, so only the phone's own texts are translated. */
   static String last(String line) {
      if (line.equals("Photo") || line.equals("Video") || line.equals("Voice message") || line.equals("Missed call") || line.equals("Declined call")) {
         return of(line);
      } else {
         return line.matches("Call \\d{2,}:\\d{2}") ? of("Call") + line.substring(4) : line;
      }
   }

   /** A text of the server or of the phone itself, which may start with a name. */
   static String said(String english) {
      String whole = of(english);
      if (language > 0 && whole.equals(english)) {
         for (String[] sentence : SENTENCES) {
            String end = sentence[0].substring(2);
            if (english.endsWith(end)) {
               return sentence[language].formatted(english.substring(0, english.length() - end.length()));
            }
         }

         if (english.startsWith("Call ")) {
            return of("Call") + english.substring(4);
         }
      }

      return whole;
   }
}
