package com.pfa.interviewai.application.port.in;

import com.pfa.interviewai.domain.model.ai.AiProviderName;
import com.pfa.interviewai.domain.model.cv.CvRecommendation;

public interface AnalyzeCvUseCase {

    /** Le nom, l'extension et la taille du fichier sont vérifiés par l'adaptateur REST. */
    CvRecommendation analyze(byte[] pdf, AiProviderName provider);
}
