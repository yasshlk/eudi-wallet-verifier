package eu.eudi.verifier.gateway.webhook;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * Strategy for resolving a hostname to an IP address.
 *
 * <p>The default implementation delegates to {@link InetAddress#getByName}.
 * A stub implementation can be injected in tests to simulate DNS rebinding attacks
 * without requiring real network changes.
 */
public interface DnsResolver {

    /**
     * Resolve the given hostname to an {@link InetAddress}.
     *
     * @param hostname the hostname or IP literal to resolve
     * @return the resolved address
     * @throws UnknownHostException if the hostname cannot be resolved
     */
    InetAddress resolve(String hostname) throws UnknownHostException;

    /**
     * Default implementation that delegates to {@link InetAddress#getByName}.
     */
    DnsResolver SYSTEM = InetAddress::getByName;
}
