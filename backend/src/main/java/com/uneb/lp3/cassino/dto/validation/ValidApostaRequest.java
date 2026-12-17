package com.uneb.lp3.cassino.dto.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Constraint(validatedBy = ApostaRequestValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidApostaRequest {

    String message() default "Os dados da aposta são inválidos";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
