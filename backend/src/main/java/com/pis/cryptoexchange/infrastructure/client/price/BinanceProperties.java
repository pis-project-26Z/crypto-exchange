package com.pis.cryptoexchange.infrastructure.client.price;

import java.net.URI;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("binance")
record BinanceProperties(boolean enabled, URI streamUrl, URI restUrl, List<String> symbols) {
}
