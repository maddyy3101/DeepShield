package com.deepshield.exception;

public final class Exceptions {
    private Exceptions() {
    }

    public static class VideoNotFoundException extends RuntimeException {
        public VideoNotFoundException() {
            super("Video not found");
        }
    }

    public static class AnalysisNotFoundException extends RuntimeException {
        public AnalysisNotFoundException(String message) {
            super(message);
        }
    }

    public static class AnalysisFailedException extends RuntimeException {
        public AnalysisFailedException(String m, Throwable t) {
            super(m, t);
        }
    }

    public static class MediaNotAnalysableException extends RuntimeException {
        public MediaNotAnalysableException(String message) {
            super(message);
        }
    }

    public static class DuplicateVideoException extends RuntimeException {
        public DuplicateVideoException() {
            super("An identical video was already uploaded");
        }
    }

    public static class RateLimitExceededException extends RuntimeException {
        public static final String MESSAGE = "Rate limit exceeded. Please try again later.";

        public RateLimitExceededException() {
            super(MESSAGE);
        }
    }

    public static class StorageException extends RuntimeException {
        public StorageException(String m, Throwable t) {
            super(m, t);
        }
    }
}
