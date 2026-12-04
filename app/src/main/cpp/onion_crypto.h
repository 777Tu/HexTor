#pragma once

#include <array>
#include <cstdint>
#include <string>
#include <vector>

namespace deeponion {

constexpr size_t TOR_CELL_SIZE = 514;
constexpr size_t TOR_CELL_PAYLOAD_SIZE = 509;

struct CircuitIdentity {
    uint32_t circuit_id;
    std::string guard_fingerprint;
    std::string middle_fingerprint;
    std::string exit_fingerprint;
    std::array<uint8_t, 32> hop1_key;
    std::array<uint8_t, 32> hop2_key;
    std::array<uint8_t, 32> hop3_key;
    uint64_t rotation_epoch;
};

std::array<uint8_t, 32> sha256(const uint8_t* data, size_t len);
std::vector<uint8_t> chacha20_xor(
    const std::array<uint8_t, 32>& key,
    const std::array<uint8_t, 12>& nonce,
    uint32_t counter,
    const uint8_t* input,
    size_t len
);

bool validate_onion_v3(const std::string& host);

CircuitIdentity create_fresh_circuit(uint64_t epoch);

std::vector<uint8_t> wrap_onion_cell(
    uint32_t circuit_id,
    uint8_t command,
    const std::vector<uint8_t>& payload,
    const CircuitIdentity& circuit
);

std::vector<uint8_t> peel_onion_cell(
    const std::vector<uint8_t>& cell,
    const CircuitIdentity& circuit
);

std::string to_hex(const uint8_t* data, size_t len);

} // namespace deeponion
