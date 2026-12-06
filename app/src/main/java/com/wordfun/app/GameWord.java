package com.wordfun.app;

/** 统一词条：内置趣味词、教材词、用户导入词都用这个结构。 */
public class GameWord {
    public String word;
    public String meaning;
    public String phonetic;
    public String bookId;
    public String bookTitle;
    public String unit;
    public String emoji;
    public String[][] skit;
    public boolean custom;

    public GameWord() {}

    public GameWord(String word, String meaning, String phonetic) {
        this.word = word; this.meaning = meaning; this.phonetic = phonetic;
    }

    public String display() {
        return word + (meaning == null || meaning.isEmpty() ? "" : "  " + meaning);
    }
}
