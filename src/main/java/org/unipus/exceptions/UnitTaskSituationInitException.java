package org.unipus.exceptions;

public class UnitTaskSituationInitException extends RuntimeException {
   public UnitTaskSituationInitException(String message) {
      super(message);
   }

   public UnitTaskSituationInitException(String message, Throwable cause) {
      super(message, cause);
   }
}
