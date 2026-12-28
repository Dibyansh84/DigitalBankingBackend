package com.digitalbank.transaction.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

//The GlobalExceptionHandler class catches errors from all controllers in one place.
//@RestControllerAdvice annotation allows Spring to handle exceptions thrown by your controllers centrally.
@RestControllerAdvice
public class GlobalExceptionHandler
{
    //This method runs when an IllegalArgumentException happens.
    //It sends back a "Bad Request" answer to the user.
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArgumentException(IllegalArgumentException exception)
    {
        //We make a box to hold the error details.
        //We use LinkedHashMap because it allows empty (null) values.
        //Map.of does not allow them, so it would crash.
        Map<String, Object> errorResponse = new LinkedHashMap<>();

        //The time when the error happened.
        errorResponse.put("timestamp", OffsetDateTime.now());

        //The status code. For this error it is 400.
        errorResponse.put("status", HttpStatus.BAD_REQUEST.value());

        //A short name for the error.
        errorResponse.put("error", "Bad Request");

        //The error message
        //Sometimes the message is empty(null).
        //In that case, we use a simple default message.
        errorResponse.put("message", exception.getMessage() !=null ? exception.getMessage(): "Invalid request");

        //Send the box back with the 400 status code.
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
    }

    //Generic Exception Handler
    //Why use a generic message?
    //We shouldn't expose internal details such as database connection failures,
    // SQL queries, or stack traces to API consumers.
    // Log the actual exception internally in a production application.

    //Handle unexpected server-side exceptions

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGlobalException(Exception exception)
    {
        Map<String, Object> errorResponse = Map.of(
                "timestamp", OffsetDateTime.now(),
                "status", HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "error", "Internal Server Error",
                "message", "Something went wrong. Please try again later"
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
    }

    // Handle malformed JSON and invalid data types
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidJson(HttpMessageNotReadableException exception)
    {
        Map<String, Object> errorResponse = Map.of(
                "timestamp", OffsetDateTime.now(),
                "status", HttpStatus.BAD_REQUEST.value(),
                "error", "Bad Request",
                "message", "Invalid request body or body type"
        );

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(errorResponse);
    }

    // This method runs when the request data breaks a rule on the DTO,
    // for example a missing field or a text that is too long.
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationException(MethodArgumentNotValidException exception)
    {
        //We look at each field that broke a rule.
        //We take the first one and make a text like "amount: must not be null".
        //If we cannot find any, we use a simple default message.
        String errorMessage = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> error.getField()+": "+error.getDefaultMessage())
                .findFirst()
                .orElse("Request Validation failed");

        //We make a box to hold the error details.
        Map<String, Object> errorResponse = new LinkedHashMap<>();

        //The time when the error happened.
        errorResponse.put("timestamp", OffsetDateTime.now());

        //The status code. For this error it is 400.
        errorResponse.put("status", HttpStatus.BAD_REQUEST.value());

        //A short name for the error.
        errorResponse.put("error", "Bad Request");

        //The error message we made above.
        errorResponse.put("message", errorMessage);

        //Send the box black with the 400 status code.
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(errorResponse);
    }

    // Handle IllegalStateException -- 400 BAD REQUEST
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalStateException(IllegalStateException ex)
    {
        Map<String, Object> response = new LinkedHashMap<>();

        response.put("timestamp", OffsetDateTime.now());
        response.put("status", HttpStatus.BAD_REQUEST.value());
        response.put("error", "Bad Request");
        response.put("message", ex.getMessage());

        return ResponseEntity.badRequest().body(response);
    }
}
