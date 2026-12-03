package moe.matsuri.nb4a.proxy.otter;

import androidx.annotation.NonNull;

import com.esotericsoftware.kryo.io.ByteBufferInput;
import com.esotericsoftware.kryo.io.ByteBufferOutput;

import org.jetbrains.annotations.NotNull;

import io.nekohasekai.sagernet.fmt.AbstractBean;
import io.nekohasekai.sagernet.fmt.KryoConverters;

/**
 * Otter Proxy (otter://) profile.
 *
 * Otter is implemented as an external process (libotter.so) which exposes a mixed
 * SOCKS5/HTTP proxy on a local port, so we only have to keep the node link and let
 * sing-box use a plain socks outbound.
 */
public class OtterBean extends AbstractBean {

    /**
     * Raw otter:// node link (base64url encoded invitation + optional #name fragment).
     */
    public String link;

    /**
     * TLS / QUIC SNI (also the certificate SAN), only used for display.
     */
    public String serverName;

    /**
     * Force TCP/TLS only carrier (server advertised enable_quic = false).
     */
    public Boolean disableQuic;

    /**
     * The otter client connects to the server itself and honours the socks
     * inbound directly, so do not let ConfigBuilder rewrite the destination
     * to a local dokodemo-door mapping port.
     */
    @Override
    public boolean canMapping() {
        return false;
    }

    @Override
    public boolean canICMPing() {
        return false;
    }

    @Override
    public void initializeDefaultValues() {
        if (serverPort == null) serverPort = 443;
        super.initializeDefaultValues();
        if (link == null) link = "";
        if (serverName == null) serverName = "";
        if (disableQuic == null) disableQuic = false;
    }

    @Override
    public void serialize(ByteBufferOutput output) {
        output.writeInt(1);
        super.serialize(output);
        output.writeString(link);
        output.writeString(serverName);
        output.writeBoolean(disableQuic);
    }

    @Override
    public void deserialize(ByteBufferInput input) {
        int version = input.readInt();
        super.deserialize(input);
        if (version >= 1) {
            link = input.readString();
            serverName = input.readString();
            disableQuic = input.readBoolean();
        }
    }

    @NotNull
    @Override
    public OtterBean clone() {
        return KryoConverters.deserialize(new OtterBean(), KryoConverters.serialize(this));
    }

    public static final Creator<OtterBean> CREATOR = new CREATOR<OtterBean>() {
        @NonNull
        @Override
        public OtterBean newInstance() {
            return new OtterBean();
        }

        @Override
        public OtterBean[] newArray(int size) {
            return new OtterBean[size];
        }
    };
}
