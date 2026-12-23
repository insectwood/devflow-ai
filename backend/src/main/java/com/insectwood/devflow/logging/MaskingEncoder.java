package com.insectwood.devflow.logging;

import java.nio.charset.Charset;

import ch.qos.logback.classic.encoder.PatternLayoutEncoder;
import ch.qos.logback.classic.spi.ILoggingEvent;

/** Masks the whole formatted event, so messages, arguments and exceptions are all covered. */
public class MaskingEncoder extends PatternLayoutEncoder {

    @Override
    public byte[] encode(ILoggingEvent event) {
        Charset charset = getCharset() == null ? Charset.defaultCharset() : getCharset();
        return LogMasker.mask(layout.doLayout(event)).getBytes(charset);
    }
}
