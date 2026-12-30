package uz.akhu.phone.mod.ui;

/** Feature-local translations; no shared dictionary changes. */
public final class LeaderWords {
   private static final String[][] TEXT = {
      {"Leaderboard", "Reyting", "Рейтинг"},
      {"No records yet.", "Hali rekordlar yo'q.", "Рекордов пока нет."},
      {"Loading records…", "Rekordlar yuklanmoqda…", "Загрузка рекордов…"},
      {"You", "Siz", "Вы"},
      {"Best scores", "Eng yaxshi natijalar", "Лучшие результаты"},
      {"Fastest time", "Eng tez vaqt", "Лучшее время"},
      {"Wins", "G'alabalar", "Победы"},
      {"No record of yours yet.", "Sizda hali rekord yo'q.", "Вашего рекорда пока нет."}
   };
   public static String t(String text) {
      int col = switch (Words.locale().getLanguage()) { case "uz" -> 1; case "ru" -> 2; default -> 0; };
      for (String[] row : TEXT) if (row[0].equals(text)) return row[col];
      return Words.of(text);
   }
}
