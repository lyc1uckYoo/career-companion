package com.careercompanion.recruitment.operations.log;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OperationLogged {

    String module();

    String action();

    String targetType() default "";

    int targetIdArgument() default -1;
}
