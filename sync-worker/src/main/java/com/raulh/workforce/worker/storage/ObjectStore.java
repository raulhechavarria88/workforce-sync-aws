package com.raulh.workforce.worker.storage;

import java.io.IOException;
import java.io.InputStream;

/**
 * Read access to the files dropped by the upstream HR system.
 */
public interface ObjectStore {

    /**
     * Opens the object for streaming. The caller owns and must close the returned stream.
     */
    InputStream open(String bucket, String key) throws IOException;
}
