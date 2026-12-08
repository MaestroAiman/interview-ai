package com.pfa.interviewai.application.service;

import com.pfa.interviewai.application.port.in.AnalyzeCvUseCase;
import com.pfa.interviewai.application.port.out.AiProviderRegistry;
import com.pfa.interviewai.application.port.out.CvTextExtractor;
import com.pfa.interviewai.domain.exception.AiUnavailableException;
import com.pfa.interviewai.domain.exception.CvRecommendationUnavailableException;
import com.pfa.interviewai.domain.exception.DomainException;
import com.pfa.interviewai.domain.exception.InvalidCvException;
import com.pfa.interviewai.domain.model.ai.AiProviderName;
import com.pfa.interviewai.domain.model.cv.CvRecommendation;

public class CvAnalysisService implements AnalyzeCvUseCase {

    public static final int MIN_TEXT_LENGTH = 100;
    static final String NO_TEXT = "PDF contains no extractable text. Scanned image PDFs are not supported";

    private final CvTextExtractor extractor;
    private final AiProviderRegistry ai;

    public CvAnalysisService(CvTextExtractor extractor, AiProviderRegistry ai) {
        this.extractor = extractor;
        this.ai = ai;
    }

    @Override
    public CvRecommendation analyze(byte[] pdf, AiProviderName provider) {
        String text = extractor.extract(pdf);
        if (text == null || text.length() < MIN_TEXT_LENGTH) {
            throw new InvalidCvException(NO_TEXT);
        }
        try {
            return ai.resolve(provider).analyzeCv(text);
        } catch (AiUnavailableException e) {
            throw e;
        } catch (DomainException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new CvRecommendationUnavailableException(e);
        }
    }
}
