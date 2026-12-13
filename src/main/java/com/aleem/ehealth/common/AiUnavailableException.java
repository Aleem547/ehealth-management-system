package com.aleem.ehealth.common;

// The AI model failed twice in a row. Shown to the patient as "please try again",
// never as an error page (see ApiExceptionHandler).
public class AiUnavailableException extends RuntimeException {

    public static final String MESSAGE =
            "The AI assistant is busy right now. Please try again in a minute.";

    public AiUnavailableException(Throwable cause) {
        super(MESSAGE, cause);
    }
}
