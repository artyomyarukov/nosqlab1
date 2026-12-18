package com.yarukov.nosql.config;

import com.datastax.oss.driver.api.core.context.DriverContext;
import com.datastax.oss.driver.api.core.addresstranslation.AddressTranslator;

import java.net.InetSocketAddress;
import java.util.Map;


public class DockerCassandraAddressTranslator implements AddressTranslator {

    private static final Map<String, Integer> HOST_PORTS = Map.of(
            "172.23.0.31", 9042,
            "172.23.0.32", 9043,
            "172.23.0.33", 9044);

    public DockerCassandraAddressTranslator(DriverContext context) {

    }

    @Override
    public InetSocketAddress translate(InetSocketAddress address) {
        Integer port = HOST_PORTS.get(address.getHostString());
        if (port == null || address.getPort() != 9042) {
            return address;
        }
        return new InetSocketAddress("127.0.0.1", port);
    }

    @Override
    public void close() {

    }
}
