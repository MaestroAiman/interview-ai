package com.pfa.interviewai.adapter.in.rest.dto;

/** questionCount absent vaut 0, comme l'int du legacy (donc refusé par la validation 1..20). */
public record StartSessionRequest(String type, String position, String difficulty, Integer questionCount) {
}
