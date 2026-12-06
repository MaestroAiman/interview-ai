package com.pfa.interviewai.adapter.out.pdf;

import com.pfa.interviewai.application.port.out.CvTextExtractor;
import com.pfa.interviewai.domain.exception.InvalidCvException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.IOException;

/** Extraction du texte d'un CV, comme le legacy : Loader.loadPDF, PDFTextStripper, strip(). */
public class PdfBoxCvTextExtractor implements CvTextExtractor {

    static final String UNREADABLE = "Could not extract text from PDF. Ensure the file is not a scanned image";

    @Override
    public String extract(byte[] pdf) {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(document).strip();
        } catch (IOException | RuntimeException e) {
            throw new InvalidCvException(UNREADABLE);
        }
    }
}
