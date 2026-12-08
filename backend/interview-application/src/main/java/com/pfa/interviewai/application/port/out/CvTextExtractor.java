package com.pfa.interviewai.application.port.out;

public interface CvTextExtractor {

    /**
     * @return le texte du PDF, sans espaces de début et de fin
     * @throws com.pfa.interviewai.domain.exception.InvalidCvException si le PDF est illisible
     */
    String extract(byte[] pdf);
}
