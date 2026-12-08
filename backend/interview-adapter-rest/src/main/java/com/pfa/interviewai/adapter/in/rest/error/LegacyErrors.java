package com.pfa.interviewai.adapter.in.rest.error;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Profil d'erreur d'un endpoint (méthode) ou d'un contrôleur entier (classe) ; DEFAULT sinon. */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface LegacyErrors {

    ErrorProfile value();
}
