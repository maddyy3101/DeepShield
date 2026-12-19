-- AnalysisResult stores the serialized metrics payload as a Java String.
-- Match the database type to that representation instead of requiring a JSONB bind.
ALTER TABLE analysis_results
    ALTER COLUMN metrics TYPE TEXT USING metrics::text;
