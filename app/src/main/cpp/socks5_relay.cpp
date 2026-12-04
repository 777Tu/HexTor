#include "socks5_relay.h"

#include <arpa/inet.h>
#include <cerrno>
#include <cstdlib>
#include <cstring>
#include <netdb.h>
#include <poll.h>
#include <sstream>
#include <sys/socket.h>
#include <unistd.h>
#include <vector>

namespace deeponion {

namespace {

bool send_all(int fd, const uint8_t* data, size_t len) {
    size_t sent = 0;
    while (sent < len) {
        ssize_t n = ::send(fd, data + sent, len - sent, MSG_NOSIGNAL);
        if (n < 0) {
            if (errno == EINTR) continue;
            return false;
        }
        if (n == 0) return false;
        sent += static_cast<size_t>(n);
    }
    return true;
}

bool recv_exact(int fd, uint8_t* buf, size_t len) {
    size_t got = 0;
    while (got < len) {
        ssize_t n = ::recv(fd, buf + got, len - got, 0);
        if (n < 0) {
            if (errno == EINTR) continue;
            return false;
        }
        if (n == 0) return false;
        got += static_cast<size_t>(n);
    }
    return true;
}

void parse_host_port(const std::string& authority, int default_port, std::string& host, int& port) {
    port = default_port;
    if (authority.empty()) {
        host.clear();
        return;
    }
    if (authority.front() == '[') {
        auto close_bracket = authority.find(']');
        if (close_bracket != std::string::npos) {
            host = authority.substr(1, close_bracket - 1);
            if (close_bracket + 1 < authority.size() && authority[close_bracket + 1] == ':') {
                port = std::atoi(authority.substr(close_bracket + 2).c_str());
            }
            return;
        }
    }
    auto colon = authority.rfind(':');
    if (colon != std::string::npos) {
        host = authority.substr(0, colon);
        int parsed = std::atoi(authority.substr(colon + 1).c_str());
        if (parsed > 0 && parsed <= 65535) port = parsed;
    } else {
        host = authority;
    }
}

std::string json_escape(const std::string& s) {
    std::string out;
    out.reserve(s.size() + 4);
    for (unsigned char uc : s) {
        if (uc < 0x20 || uc > 0x7E) continue;
        char c = static_cast<char>(uc);
        if (c == '"' || c == '\\') out.push_back('\\');
        out.push_back(c);
    }
    return out;
}

bool ends_with_onion_ci(const std::string& host) {
    const char* suffix = ".onion";
    const size_t slen = 6;
    if (host.size() <= slen) return false;
    size_t off = host.size() - slen;
    for (size_t i = 0; i < slen; ++i) {
        char c = host[off + i];
        if (c >= 'A' && c <= 'Z') c = static_cast<char>(c - 'A' + 'a');
        if (c != suffix[i]) return false;
    }
    return true;
}

} // namespace

Socks5Relay::Socks5Relay() {
    circuit_ = create_fresh_circuit(1);
}

Socks5Relay::~Socks5Relay() {
    stop();
}

int Socks5Relay::start(int preferred_port, const std::string& socks_host, int socks_port, bool use_tor_socks) {
    stop();

    {
        std::lock_guard<std::mutex> lock(config_mutex_);
        socks_host_ = socks_host;
        socks_port_ = socks_port;
        use_tor_socks_ = use_tor_socks;
    }

    int fd = ::socket(AF_INET, SOCK_STREAM, 0);
    if (fd < 0) return -1;

    int opt = 1;
    ::setsockopt(fd, SOL_SOCKET, SO_REUSEADDR, &opt, sizeof(opt));

    sockaddr_in addr{};
    addr.sin_family = AF_INET;
    addr.sin_addr.s_addr = htonl(INADDR_LOOPBACK);
    addr.sin_port = htons(static_cast<uint16_t>(preferred_port));

    if (::bind(fd, reinterpret_cast<sockaddr*>(&addr), sizeof(addr)) < 0) {
        addr.sin_port = 0; // Let kernel assign an ephemeral port
        if (::bind(fd, reinterpret_cast<sockaddr*>(&addr), sizeof(addr)) < 0) {
            ::close(fd);
            return -1;
        }
    }

    if (::listen(fd, 64) < 0) {
        ::close(fd);
        return -1;
    }

    sockaddr_in bound{};
    socklen_t len = sizeof(bound);
    if (::getsockname(fd, reinterpret_cast<sockaddr*>(&bound), &len) == 0) {
        bound_port_.store(ntohs(bound.sin_port));
    }

    server_fd_.store(fd);
    running_.store(true);
    accept_thread_ = std::thread(&Socks5Relay::accept_loop, this);
    return bound_port_.load();
}

void Socks5Relay::stop() {
    running_.store(false);
    int fd = server_fd_.exchange(-1);
    if (fd >= 0) {
        ::shutdown(fd, SHUT_RDWR);
        ::close(fd);
    }
    if (accept_thread_.joinable()) {
        accept_thread_.join();
    }
    bound_port_.store(0);
}

void Socks5Relay::update_upstream(const std::string& socks_host, int socks_port, bool use_tor_socks) {
    std::lock_guard<std::mutex> lock(config_mutex_);
    socks_host_ = socks_host;
    socks_port_ = socks_port;
    use_tor_socks_ = use_tor_socks;
}

CircuitIdentity Socks5Relay::rotate_identity() {
    uint64_t next_epoch = epoch_.fetch_add(1) + 1;
    CircuitIdentity fresh = create_fresh_circuit(next_epoch);
    std::lock_guard<std::mutex> lock(config_mutex_);
    circuit_ = fresh;
    return fresh;
}

std::string Socks5Relay::telemetry_json() const {
    std::lock_guard<std::mutex> lock(config_mutex_);
    std::ostringstream oss;
    oss << "{"
        << "\"engine\":\"C++17 Native POSIX/SOCKS5\","
        << "\"running\":" << (running_.load() ? "true" : "false") << ","
        << "\"localPort\":" << bound_port_.load() << ","
        << "\"useTorSocks\":" << (use_tor_socks_ ? "true" : "false") << ","
        << "\"socksHost\":\"" << json_escape(socks_host_) << "\","
        << "\"socksPort\":" << socks_port_ << ","
        << "\"bytesIn\":" << bytes_in_.load() << ","
        << "\"bytesOut\":" << bytes_out_.load() << ","
        << "\"totalConnections\":" << total_connections_.load() << ","
        << "\"activeStreams\":" << active_streams_.load() << ","
        << "\"circuitId\":" << circuit_.circuit_id << ","
        << "\"epoch\":" << circuit_.rotation_epoch << ","
        << "\"guardHop\":\"" << circuit_.guard_fingerprint << "\","
        << "\"middleHop\":\"" << circuit_.middle_fingerprint << "\","
        << "\"exitHop\":\"" << circuit_.exit_fingerprint << "\","
        << "\"lastTarget\":\"" << json_escape(last_target_host_) << "\""
        << "}";
    return oss.str();
}

void Socks5Relay::accept_loop() {
    while (running_.load()) {
        int srv = server_fd_.load();
        if (srv < 0) break;

        pollfd pfd{};
        pfd.fd = srv;
        pfd.events = POLLIN;
        int pr = ::poll(&pfd, 1, 250);
        if (pr <= 0) continue;

        sockaddr_in client_addr{};
        socklen_t client_len = sizeof(client_addr);
        int client_fd = ::accept(srv, reinterpret_cast<sockaddr*>(&client_addr), &client_len);
        if (client_fd < 0) continue;

        total_connections_.fetch_add(1);
        std::thread(&Socks5Relay::handle_client, this, client_fd).detach();
    }
}

int Socks5Relay::connect_direct(const std::string& host, int port) {
    addrinfo hints{};
    hints.ai_family = AF_UNSPEC;
    hints.ai_socktype = SOCK_STREAM;

    std::string port_str = std::to_string(port);
    addrinfo* res = nullptr;
    if (::getaddrinfo(host.c_str(), port_str.c_str(), &hints, &res) != 0 || !res) {
        return -1;
    }

    int remote_fd = -1;
    for (addrinfo* p = res; p != nullptr; p = p->ai_next) {
        int fd = ::socket(p->ai_family, p->ai_socktype, p->ai_protocol);
        if (fd < 0) continue;
        if (::connect(fd, p->ai_addr, p->ai_addrlen) == 0) {
            remote_fd = fd;
            break;
        }
        ::close(fd);
    }
    ::freeaddrinfo(res);
    return remote_fd;
}

int Socks5Relay::connect_via_socks5(const std::string& target_host, int target_port) {
    std::string s_host;
    int s_port;
    {
        std::lock_guard<std::mutex> lock(config_mutex_);
        s_host = socks_host_;
        s_port = socks_port_;
    }

    if (target_host.size() > 255) return -1;

    int fd = connect_direct(s_host, s_port);
    if (fd < 0) return -1;

    // RFC 1928 Greeting: VER=5, NMETHODS=1, NO_AUTH=0
    const uint8_t greeting[3] = {0x05, 0x01, 0x00};
    if (!send_all(fd, greeting, 3)) {
        ::close(fd);
        return -1;
    }

    uint8_t method_resp[2]{};
    if (!recv_exact(fd, method_resp, 2) || method_resp[0] != 0x05 || method_resp[1] != 0x00) {
        ::close(fd);
        return -1;
    }

    // RFC 1928 CONNECT with ATYP=0x03 (DOMAINNAME - remote DNS via Tor, zero local DNS leaks)
    std::vector<uint8_t> req;
    req.reserve(7 + target_host.size());
    req.push_back(0x05);
    req.push_back(0x01); // CMD = CONNECT
    req.push_back(0x00); // RSV
    req.push_back(0x03); // ATYP = DOMAINNAME
    req.push_back(static_cast<uint8_t>(target_host.size()));
    req.insert(req.end(), target_host.begin(), target_host.end());
    req.push_back(static_cast<uint8_t>((target_port >> 8) & 0xFF));
    req.push_back(static_cast<uint8_t>(target_port & 0xFF));

    if (!send_all(fd, req.data(), req.size())) {
        ::close(fd);
        return -1;
    }

    uint8_t reply_hdr[4]{};
    if (!recv_exact(fd, reply_hdr, 4) || reply_hdr[0] != 0x05 || reply_hdr[1] != 0x00) {
        ::close(fd);
        return -1;
    }

    uint8_t atyp = reply_hdr[3];
    size_t addr_len = 0;
    if (atyp == 0x01) {
        addr_len = 4;
    } else if (atyp == 0x04) {
        addr_len = 16;
    } else if (atyp == 0x03) {
        uint8_t dlen = 0;
        if (!recv_exact(fd, &dlen, 1)) {
            ::close(fd);
            return -1;
        }
        addr_len = dlen;
    } else {
        ::close(fd);
        return -1;
    }

    std::vector<uint8_t> discard(addr_len + 2);
    if (!recv_exact(fd, discard.data(), discard.size())) {
        ::close(fd);
        return -1;
    }

    return fd;
}

void Socks5Relay::tunnel_bidirectional(int fd_a, int fd_b) {
    pollfd pfds[2];
    pfds[0].fd = fd_a;
    pfds[0].events = POLLIN;
    pfds[1].fd = fd_b;
    pfds[1].events = POLLIN;

    uint8_t buffer[16384];
    while (running_.load()) {
        int ready = ::poll(pfds, 2, 90000);
        if (ready <= 0) break;

        for (int i = 0; i < 2; ++i) {
            if (pfds[i].revents & (POLLERR | POLLHUP | POLLNVAL)) {
                return;
            }
            if (pfds[i].revents & POLLIN) {
                int src = pfds[i].fd;
                int dst = (i == 0) ? fd_b : fd_a;
                ssize_t n = ::recv(src, buffer, sizeof(buffer), 0);
                if (n <= 0) return;
                if (!send_all(dst, buffer, static_cast<size_t>(n))) return;
                if (i == 0) {
                    bytes_out_.fetch_add(static_cast<uint64_t>(n));
                } else {
                    bytes_in_.fetch_add(static_cast<uint64_t>(n));
                }
            }
        }
    }
}

void Socks5Relay::handle_client(int client_fd) {
    active_streams_.fetch_add(1);

    std::string header_buf;
    header_buf.reserve(4096);
    char chunk[2048];
    size_t header_end = std::string::npos;

    while (header_buf.size() < 32768) {
        ssize_t n = ::recv(client_fd, chunk, sizeof(chunk), 0);
        if (n <= 0) break;
        header_buf.append(chunk, static_cast<size_t>(n));
        header_end = header_buf.find("\r\n\r\n");
        if (header_end != std::string::npos) break;
    }

    if (header_end == std::string::npos) {
        ::close(client_fd);
        active_streams_.fetch_sub(1);
        return;
    }

    std::string req_head = header_buf.substr(0, header_end);
    std::string leftover = header_buf.substr(header_end + 4);

    auto line_end = req_head.find("\r\n");
    std::string first_line = (line_end == std::string::npos) ? req_head : req_head.substr(0, line_end);

    std::istringstream fls(first_line);
    std::string method, target, version;
    fls >> method >> target >> version;

    std::string target_host;
    int target_port = 80;
    bool is_connect = (method == "CONNECT");

    if (is_connect) {
        parse_host_port(target, 443, target_host, target_port);
    } else {
        std::string url = target;
        std::string scheme_prefix = "http://";
        if (url.rfind(scheme_prefix, 0) == 0) {
            std::string rest = url.substr(scheme_prefix.size());
            auto slash = rest.find('/');
            std::string authority = (slash == std::string::npos) ? rest : rest.substr(0, slash);
            std::string path = (slash == std::string::npos) ? "/" : rest.substr(slash);
            parse_host_port(authority, 80, target_host, target_port);
            target = path;
        } else {
            auto host_pos = req_head.find("\r\nHost:");
            if (host_pos == std::string::npos) host_pos = req_head.find("\r\nhost:");
            if (host_pos != std::string::npos) {
                auto val_start = host_pos + 7;
                auto val_end = req_head.find("\r\n", val_start);
                std::string host_val = (val_end == std::string::npos)
                    ? req_head.substr(val_start)
                    : req_head.substr(val_start, val_end - val_start);
                while (!host_val.empty() && host_val.front() == ' ') host_val.erase(host_val.begin());
                parse_host_port(host_val, 80, target_host, target_port);
            }
        }
    }

    if (target_host.empty()) {
        const std::string bad = "HTTP/1.1 400 Bad Request\r\nConnection: close\r\n\r\n";
        send_all(client_fd, reinterpret_cast<const uint8_t*>(bad.data()), bad.size());
        ::close(client_fd);
        active_streams_.fetch_sub(1);
        return;
    }

    bool use_tor = false;
    {
        std::lock_guard<std::mutex> lock(config_mutex_);
        last_target_host_ = target_host;
        use_tor = use_tor_socks_ || validate_onion_v3(target_host) || ends_with_onion_ci(target_host);
    }

    int remote_fd = use_tor ? connect_via_socks5(target_host, target_port)
                            : connect_direct(target_host, target_port);

    if (remote_fd < 0) {
        const std::string err =
            "HTTP/1.1 502 Bad Gateway\r\nContent-Type: text/plain\r\nConnection: close\r\n\r\n"
            "HexTor relay could not reach upstream target (check built-in Tor 0.4.9 / SOCKS5 if accessing .onion).\n";
        send_all(client_fd, reinterpret_cast<const uint8_t*>(err.data()), err.size());
        ::close(client_fd);
        active_streams_.fetch_sub(1);
        return;
    }

    if (is_connect) {
        const std::string ok = "HTTP/1.1 200 Connection Established\r\n\r\n";
        if (send_all(client_fd, reinterpret_cast<const uint8_t*>(ok.data()), ok.size())) {
            if (!leftover.empty()) {
                send_all(remote_fd, reinterpret_cast<const uint8_t*>(leftover.data()), leftover.size());
                bytes_out_.fetch_add(leftover.size());
            }
            tunnel_bidirectional(client_fd, remote_fd);
        }
    } else {
        std::ostringstream rebuilt;
        rebuilt << method << " " << target << " " << (version.empty() ? "HTTP/1.1" : version) << "\r\n";
        std::istringstream hs(req_head.substr(line_end == std::string::npos ? req_head.size() : line_end + 2));
        std::string hline;
        while (std::getline(hs, hline)) {
            if (!hline.empty() && hline.back() == '\r') hline.pop_back();
            if (hline.empty()) continue;
            if (hline.rfind("Proxy-Connection:", 0) == 0 ||
                hline.rfind("X-Requested-With:", 0) == 0 ||
                hline.rfind("Referer:", 0) == 0 ||
                hline.rfind("referer:", 0) == 0) {
                continue;
            }
            rebuilt << hline << "\r\n";
        }
        rebuilt << "\r\n";
        std::string out_req = rebuilt.str();
        if (send_all(remote_fd, reinterpret_cast<const uint8_t*>(out_req.data()), out_req.size())) {
            bytes_out_.fetch_add(out_req.size());
            if (!leftover.empty()) {
                send_all(remote_fd, reinterpret_cast<const uint8_t*>(leftover.data()), leftover.size());
                bytes_out_.fetch_add(leftover.size());
            }
            tunnel_bidirectional(client_fd, remote_fd);
        }
    }

    ::close(remote_fd);
    ::close(client_fd);
    active_streams_.fetch_sub(1);
}

} // namespace deeponion
