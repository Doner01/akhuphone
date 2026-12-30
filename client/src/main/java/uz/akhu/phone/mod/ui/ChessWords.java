package uz.akhu.phone.mod.ui;

/** Chess-local copy keeps this feature independent of the shared 2.1 screens. */
public final class ChessWords {
   private static final String[][] TEXT = {
      {"Chess", "Shaxmat", "Шахматы"},
      {"Loading chess…", "Shaxmat yuklanmoqda…", "Загрузка шахмат…"},
      {"Join an updated server to play.", "O'ynash uchun yangi serverga kiring.", "Зайдите на обновлённый сервер."},
      {"Invite a friend to play.", "Do'stingizni o'yinga taklif qiling.", "Пригласите друга на партию."},
      {"Invite", "Taklif qilish", "Пригласить"},
      {"Accept", "Qabul qilish", "Принять"},
      {"Decline", "Rad etish", "Отклонить"},
      {"Cancel", "Bekor qilish", "Отмена"},
      {"Waiting for your friend.", "Do'stingizni kuting.", "Ждём вашего друга."},
      {"Your friend invited you.", "Do'stingiz sizni taklif qildi.", "Друг приглашает вас."},
      {"Your turn", "Sizning yurishingiz", "Ваш ход"},
      {"Friend's turn", "Do'stingizning yurishi", "Ход друга"},
      {"Check", "Shoh", "Шах"},
      {"Choose a promotion", "Figurani tanlang", "Выберите фигуру"},
      {"Queen", "Farzin", "Ферзь"},
      {"Rook", "Rux", "Ладья"},
      {"Bishop", "Fil", "Слон"},
      {"Knight", "Ot", "Конь"},
      {"Resign", "Taslim bo'lish", "Сдаться"},
      {"Really resign?", "Taslim bo'lasizmi?", "Точно сдаться?"},
      {"Offer draw", "Durang taklif qilish", "Предложить ничью"},
      {"Draw offered", "Durang taklif qilindi", "Ничья предложена"},
      {"Accept draw", "Durangni qabul qilish", "Принять ничью"},
      {"No draw", "Durangni rad etish", "Отклонить ничью"},
      {"Claim draw", "Durang talab qilish", "Заявить ничью"},
      {"Claim with move", "Yurish bilan durang", "Заявить ничью ходом"},
      {"Choose a move to claim draw.", "Durang uchun yurishni tanlang.", "Выберите ход для заявления ничьей."},
      {"Chess invitation", "Shaxmatga taklif", "Приглашение в шахматы"},
      {"Your turn in chess", "Shaxmatda sizning yurishingiz", "Ваш ход в шахматах"},
      {"You won", "Siz yutdingiz", "Вы победили"},
      {"Your friend won", "Do'stingiz yutdi", "Друг победил"},
      {"Checkmate", "Mot", "Мат"},
      {"Resignation", "Taslim bo'ldi", "Сдача"},
      {"Draw", "Durang", "Ничья"},
      {"Stalemate", "Pat", "Пат"},
      {"Insufficient material", "Figuralar yetarli emas", "Недостаточно фигур"},
      {"By agreement", "Kelishuv bo'yicha", "По соглашению"},
      {"Repetition / 50 moves", "Takrorlash / 50 yurish", "Повторение / 50 ходов"},
      {"Fivefold repetition", "Besh marta takrorlash", "Пятикратное повторение"},
      {"75 moves", "75 yurish", "75 ходов"},
      {"Invitation declined", "Taklif rad etildi", "Приглашение отклонено"},
      {"Play again", "Yana o'ynash", "Ещё партия"},
      {"Select a piece, then a marked square.", "Figura va belgilangan katakni tanlang.", "Выберите фигуру, затем отмеченное поле."},
      {"Games are saved on the server.", "O'yinlar serverda saqlanadi.", "Партии сохраняются на сервере."}
   };

   public static String t(String english) {
      String language = Words.locale().getLanguage();
      int i = language.equals("uz") ? 1 : language.equals("ru") ? 2 : 0;
      if (i != 0) for (String[] row : TEXT) if (row[0].equals(english)) return row[i];
      return english;
   }
}
