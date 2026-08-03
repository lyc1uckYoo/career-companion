package com.careercompanion.rag.knowledge.ingestion;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TikaDocumentParserTest {

    private final TikaDocumentParser parser = new TikaDocumentParser();

    @Test
    void parsesMarkdownAndCleansWhitespace() {
        byte[] content = (
                "# Career Knowledge\r\n\r\n"
                        + "  Query   rewrite\tand hybrid retrieval.  \r\n"
        ).getBytes(StandardCharsets.UTF_8);

        DocumentParser.ParsedDocument result = parser.parse(
                content,
                "knowledge.md",
                "text/markdown"
        );

        assertThat(result.text())
                .contains("Career Knowledge")
                .contains("Query rewrite and hybrid retrieval.");
        assertThat(result.parserName()).isEqualTo("apache-tika");
    }

    @Test
    void parsesWordDocument() throws Exception {
        byte[] content;
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.createParagraph().createRun()
                    .setText("Word knowledge ingestion works");
            document.write(output);
            content = output.toByteArray();
        }

        DocumentParser.ParsedDocument result = parser.parse(
                content,
                "knowledge.docx",
                "application/vnd.openxmlformats-officedocument"
                        + ".wordprocessingml.document"
        );

        assertThat(result.text())
                .contains("Word knowledge ingestion works");
    }

    @Test
    void parsesPdfDocument() throws Exception {
        byte[] content;
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream stream =
                         new PDPageContentStream(document, page)) {
                stream.beginText();
                stream.setFont(new PDType1Font(
                        Standard14Fonts.FontName.HELVETICA), 12);
                stream.newLineAtOffset(72, 720);
                stream.showText("PDF knowledge ingestion works");
                stream.endText();
            }
            document.save(output);
            content = output.toByteArray();
        }

        DocumentParser.ParsedDocument result = parser.parse(
                content,
                "knowledge.pdf",
                "application/pdf"
        );

        assertThat(result.text())
                .contains("PDF knowledge ingestion works");
    }

    @Test
    void rejectsDocumentsWhoseExtractedTextExceedsTheConfiguredLimit() {
        TikaDocumentParser limited = new TikaDocumentParser(40, 5_000L);
        byte[] content = (
                "# Oversized\n"
                        + "This extracted text is deliberately longer "
                        + "than the configured safe character limit."
        ).getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> limited.parse(
                content,
                "oversized.md",
                "text/markdown"
        )).isInstanceOfSatisfying(
                KnowledgeIngestionException.class,
                exception -> assertThat(exception.code())
                        .isEqualTo("KNOWLEDGE_DOCUMENT_TEXT_LIMIT_EXCEEDED")
        );
    }
}
