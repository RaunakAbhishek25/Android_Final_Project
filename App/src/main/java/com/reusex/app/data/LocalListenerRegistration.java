package com.reusex.app.data;

/**
 * Handle for unregistering local in-memory listeners (e.g., chat updates).
 */
public interface LocalListenerRegistration {
    void remove();
}
