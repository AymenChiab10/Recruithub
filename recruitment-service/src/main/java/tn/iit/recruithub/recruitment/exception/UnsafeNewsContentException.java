package tn.iit.recruithub.recruitment.exception;

public class UnsafeNewsContentException extends RuntimeException {
    public UnsafeNewsContentException(String field) {
        super("HTML brut et URL javascript: interdits dans le champ « " + field + " »");
    }
}
