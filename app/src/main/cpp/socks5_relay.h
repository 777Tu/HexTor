#pragma once

#include "onion_crypto.h"

#include <atomic>
#include <cstdint>
#include <mutex>
#include <string>
#include <thread>

namespace deeponion {

class Socks5Relay {
public:
    Socks5Relay();
    ~Socks5Relay();

    int start(int preferred_port, const std::string& socks_host, int socks_port, bool use_tor_socks);
    void stop();
    void update_upstream(const std::string& socks_host, int socks_port, bool use_tor_socks);

    bool is_running() const { return running_.load(); }
    int bound_port() const { return bound_port_.load(); }

    CircuitIdentity rotate_identity();
    std::string telemetry_json() const;

private:
    void accept_loop();
    void handle_client(int client_fd);
    int connect_direct(const std::string& host, int port);
    int connect_via_socks5(const std::string& target_host, int target_port);
    void tunnel_bidirectional(int fd_a, int fd_b);

    std::atomic<bool> running_{false};
    std::atomic<int> server_fd_{-1};
    std::atomic<int> bound_port_{0};

    std::atomic<uint64_t> bytes_in_{0};
    std::atomic<uint64_t> bytes_out_{0};
    std::atomic<uint64_t> total_connections_{0};
    std::atomic<int64_t> active_streams_{0};
    std::atomic<uint64_t> epoch_{1};

    mutable std::mutex config_mutex_;
    std::string socks_host_{"127.0.0.1"};
    int socks_port_{9050};
    bool use_tor_socks_{false};
    std::string last_target_host_{"none"};
    CircuitIdentity circuit_;

    std::thread accept_thread_;
};

} // namespace deeponion
