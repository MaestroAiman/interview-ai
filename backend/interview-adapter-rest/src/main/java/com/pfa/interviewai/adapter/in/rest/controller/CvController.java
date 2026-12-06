package com.pfa.interviewai.adapter.in.rest.controller;

import com.pfa.interviewai.adapter.in.rest.ai.AiProviderResolver;
import com.pfa.interviewai.adapter.in.rest.dto.CvAnalysisResponse;
import com.pfa.interviewai.adapter.in.rest.error.ApiException;
import com.pfa.interviewai.adapter.in.rest.error.ErrorProfile;
import com.pfa.interviewai.adapter.in.rest.error.LegacyErrors;
import com.pfa.interviewai.adapter.in.rest.mapper.JsonMapper;
import com.pfa.interviewai.application.port.in.AnalyzeCvUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Locale;

/**
 * Analyse de CV (endpoint 13), multipart avec le champ {@code file}. L'extension est contrôlée sur le nom
 * du fichier et la taille plafonnée à 5 Mo, comme le legacy ; le serveur accepte jusqu'à 10 Mo pour que
 * ce soit ce message métier (400) qui réponde, et non un 413.
 */
@RestController
@RequestMapping("/api/cv")
class CvController {

    private static final Logger log = LoggerFactory.getLogger(CvController.class);

    static final long MAX_BYTES = 5L * 1024 * 1024;

    private final AnalyzeCvUseCase analyzeCv;

    CvController(AnalyzeCvUseCase analyzeCv) {
        this.analyzeCv = analyzeCv;
    }

    @PostMapping("/analyze")
    @LegacyErrors(ErrorProfile.CV)
    CvAnalysisResponse analyze(@RequestParam(value = "file", required = false) MultipartFile file,
                               @RequestHeader(value = AiProviderResolver.HEADER, required = false) String provider) {
        if (file == null) {
            throw ApiException.badRequest("No file uploaded");
        }
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            throw ApiException.badRequest("Only PDF files are accepted");
        }
        if (file.getSize() > MAX_BYTES) {
            throw ApiException.badRequest("File too large. Maximum allowed size is 5 MB");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            log.warn("CV stream read error: {}", e.getMessage());
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not read uploaded file");
        }
        return JsonMapper.cv(analyzeCv.analyze(bytes, AiProviderResolver.fromHeader(provider)));
    }
}
