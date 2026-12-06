package com.aleem.ehealth.knowledge;

import java.util.ArrayList;
import java.util.List;

// Splits a Markdown document into one chunk per "## " section.
// One topic per chunk makes search precise: a question about the ICU
// matches the ICU section, not a blurry average of the whole document.
public final class DocumentChunker {

    // Long sections are split further at paragraph breaks, so no chunk gets too big
    static final int MAX_CHARS = 1200;

    private DocumentChunker() {
    }

    public static List<Chunk> chunk(String source, String markdown) {
        List<Chunk> chunks = new ArrayList<>();
        String title = source;
        String section = "Introduction";
        StringBuilder body = new StringBuilder();

        for (String line : markdown.split("\\R")) {
            if (line.startsWith("# ")) {
                title = line.substring(2).trim();
            } else if (line.startsWith("## ")) {
                addSection(chunks, source, title, section, body.toString());
                section = line.substring(3).trim();
                body.setLength(0);
            } else {
                body.append(line).append('\n');
            }
        }
        addSection(chunks, source, title, section, body.toString());
        return chunks;
    }

    private static void addSection(List<Chunk> chunks, String source, String title,
                                   String section, String body) {
        String text = body.strip();
        if (text.isEmpty()) {
            return;
        }
        for (String piece : splitByParagraphs(text)) {
            // Each chunk starts with "Title > Section", so it still makes sense
            // on its own, and the model knows where it came from
            String content = title + " > " + section + "\n\n" + piece;
            chunks.add(new Chunk(source, section, chunks.size(), content));
        }
    }

    private static List<String> splitByParagraphs(String text) {
        List<String> pieces = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String paragraph : text.split("\\n\\s*\\n")) {
            if (!current.isEmpty() && current.length() + paragraph.length() > MAX_CHARS) {
                pieces.add(current.toString().strip());
                current.setLength(0);
            }
            current.append(paragraph.strip()).append("\n\n");
        }
        if (!current.isEmpty()) {
            pieces.add(current.toString().strip());
        }
        return pieces;
    }
}