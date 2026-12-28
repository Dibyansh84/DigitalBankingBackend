package com.digitalbank.transaction.exception;

//This is a custom error class.
//We use it when the same idempotency key is sent again.
//An idempotency key is a unique ID that makes sure a request is not done twice.
//"RuntimeException" means Java does not force us to catch this error.
public class DuplicateIdempotencyKeyException extends RuntimeException
{
    //This is a constructor. It runs when we create this error.
    //"message" is the text that explains what went wrong.
    public DuplicateIdempotencyKeyException(String message)
    {
        //Send the message up to the parent class(RuntimeException).
        //Then the message can be shown in logs or to the user.
        super(message);
    }
}
