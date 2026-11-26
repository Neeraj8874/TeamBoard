package com.teamboard.support;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.List;

/** Runs Jakarta Bean Validation the same way Spring validates {@code @Validated} properties. */
public final class BeanValidation {

  private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();

  private BeanValidation() {}

  /** Returns the messages of every violated constraint; empty when {@code bean} is valid. */
  public static List<String> violationsOf(Object bean) {
    Validator validator = FACTORY.getValidator();
    return validator.validate(bean).stream().map(BeanValidation::describe).sorted().toList();
  }

  private static String describe(ConstraintViolation<Object> violation) {
    return violation.getPropertyPath() + ": " + violation.getMessage();
  }
}
