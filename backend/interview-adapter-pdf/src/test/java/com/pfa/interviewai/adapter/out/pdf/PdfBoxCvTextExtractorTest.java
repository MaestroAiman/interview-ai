package com.pfa.interviewai.adapter.out.pdf;

import com.pfa.interviewai.domain.exception.InvalidCvException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PdfBoxCvTextExtractorTest {

    private final PdfBoxCvTextExtractor extractor = new PdfBoxCvTextExtractor();

    private static byte[] pdf(String... lines) throws IOException {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            if (lines.length > 0) {
                try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                    content.beginText();
                    content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    content.newLineAtOffset(50, 700);
                    for (String line : lines) {
                        content.showText(line);
                        content.newLineAtOffset(0, -15);
                    }
                    content.endText();
                }
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    @Test
    void extractsAndStripsText() throws IOException {
        String text = extractor.extract(pdf("Jane Doe", "Senior Java Developer"));
        assertThat(text).startsWith("Jane Doe").contains("Senior Java Developer").doesNotEndWith("\n");
    }

    @Test
    void emptyPageGivesEmptyText() throws IOException {
        assertThat(extractor.extract(pdf())).isEmpty();
    }

    @Test
    void invalidBytesGiveLegacyMessage() {
        assertThatThrownBy(() -> extractor.extract("not a pdf".getBytes()))
                .isInstanceOf(InvalidCvException.class)
                .hasMessage("Could not extract text from PDF. Ensure the file is not a scanned image");
    }
}
