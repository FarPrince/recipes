package com.flauschcode.broccoli.recipe.cooking;

import java.util.ArrayList;
import java.util.List;

public class PageableRecipe {

    private List<Page> pages = new ArrayList<>();

    public List<Page> getPages() {
        return pages;
    }

    public void addPage(Page page) {
        this.pages.add(page);
    }

    public static class Page {

        private String title;
        private String text;
        private String section;

        public Page(String title, String text) {
            this(title, text, null);
        }

        public Page(String title, String text, String section) {
            this.title = title;
            this.text = text;
            this.section = section;
        }

        public String getSection() {
            return section;
        }

        public String getTitle() {
            return title;
        }

        public String getText() {
            return text;
        }
    }
}
