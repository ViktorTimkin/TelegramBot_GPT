package org.example.bot.util;

import okhttp3.OkHttpClient;
import okhttp3.dnsoverhttps.DnsOverHttps;
import okhttp3.HttpUrl;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;

public class HttpClientProvider {
    private static final OkHttpClient DNS_CLIENT = new OkHttpClient.Builder().build();

    private static final DnsOverHttps DOH_DNS;

    static {
        try {
            DOH_DNS = new DnsOverHttps.Builder()
                    .client(DNS_CLIENT)
                    .url(HttpUrl.get("https://cloudflare-dns.com/dns-query"))
                    .bootstrapDnsHosts(
                            InetAddress.getByName("1.1.1.1"),
                            InetAddress.getByName("1.0.0.1")
                    )
                    .build();
        } catch (UnknownHostException e) {
            throw new RuntimeException(e);
        }
    }

    public static final OkHttpClient COMMON_HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(Duration.ofSeconds(10))
            .readTimeout(Duration.ofSeconds(60))
            .callTimeout(Duration.ofSeconds(90))
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .dns(DOH_DNS)
            .build();
}
