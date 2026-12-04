#include "onion_crypto.h"

#include <algorithm>
#include <cctype>
#include <chrono>
#include <cstring>
#include <random>

namespace deeponion {

namespace {

inline uint32_t rotr32(uint32_t v, int n) {
    return (v >> n) | (v << (32 - n));
}

inline uint32_t rotl32(uint32_t v, int n) {
    return (v << n) | (v >> (32 - n));
}

inline uint32_t load_le32(const uint8_t* p) {
    return static_cast<uint32_t>(p[0]) |
           (static_cast<uint32_t>(p[1]) << 8) |
           (static_cast<uint32_t>(p[2]) << 16) |
           (static_cast<uint32_t>(p[3]) << 24);
}

inline void store_le32(uint8_t* p, uint32_t v) {
    p[0] = static_cast<uint8_t>(v & 0xFF);
    p[1] = static_cast<uint8_t>((v >> 8) & 0xFF);
    p[2] = static_cast<uint8_t>((v >> 16) & 0xFF);
    p[3] = static_cast<uint8_t>((v >> 24) & 0xFF);
}

constexpr uint32_t SHA256_K[64] = {
    0x428a2f98u, 0x71374491u, 0xb5c0fbcfu, 0xe9b5dba5u, 0x3956c25bu, 0x59f111f1u, 0x923f82a4u, 0xab1c5ed5u,
    0xd807aa98u, 0x12835b01u, 0x243185beu, 0x550c7dc3u, 0x72be5d74u, 0x80deb1feu, 0x9bdc06a7u, 0xc19bf174u,
    0xe49b69c1u, 0xefbe4786u, 0x0fc19dc6u, 0x240ca1ccu, 0x2de92c6fu, 0x4a7484aau, 0x5cb0a9dcu, 0x76f988dau,
    0x983e5152u, 0xa831c66du, 0xb00327c8u, 0xbf597fc7u, 0xc6e00bf3u, 0xd5a79147u, 0x06ca6351u, 0x14292967u,
    0x27b70a85u, 0x2e1b2138u, 0x4d2c6dfcu, 0x53380d13u, 0x650a7354u, 0x766a0abbu, 0x81c2c92eu, 0x92722c85u,
    0xa2bfe8a1u, 0xa81a664bu, 0xc24b8b70u, 0xc76c51a3u, 0xd192e819u, 0xd6990624u, 0xf40e3585u, 0x106aa070u,
    0x19a4c116u, 0x1e376c08u, 0x2748774cu, 0x34b0bcb5u, 0x391c0cb3u, 0x4ed8aa4au, 0x5b9cca4fu, 0x682e6ff3u,
    0x748f82eeu, 0x78a5636fu, 0x84c87814u, 0x8cc70208u, 0x90befffau, 0xa4506cebu, 0xbef9a3f7u, 0xc67178f2u
};

inline void chacha_quarter_round(uint32_t& a, uint32_t& b, uint32_t& c, uint32_t& d) {
    a += b; d ^= a; d = rotl32(d, 16);
    c += d; b ^= c; b = rotl32(b, 12);
    a += b; d ^= a; d = rotl32(d, 8);
    c += d; b ^= c; b = rotl32(b, 7);
}

int base32_char_val(char ch) {
    char c = static_cast<char>(std::tolower(static_cast<unsigned char>(ch)));
    if (c >= 'a' && c <= 'z') return c - 'a';
    if (c >= '2' && c <= '7') return 26 + (c - '2');
    return -1;
}

std::vector<uint8_t> base32_decode(const std::string& input) {
    std::vector<uint8_t> out;
    int buffer = 0;
    int bits_left = 0;
    for (char ch : input) {
        int val = base32_char_val(ch);
        if (val < 0) return {};
        buffer = (buffer << 5) | val;
        bits_left += 5;
        if (bits_left >= 8) {
            bits_left -= 8;
            out.push_back(static_cast<uint8_t>((buffer >> bits_left) & 0xFF));
        }
    }
    return out;
}

} // namespace

std::array<uint8_t, 32> sha256(const uint8_t* data, size_t len) {
    uint32_t h[8] = {
        0x6a09e667u, 0xbb67ae85u, 0x3c6ef372u, 0xa54ff53au,
        0x510e527fu, 0x9b05688cu, 0x1f83d9abu, 0x5be0cd19u
    };

    std::vector<uint8_t> msg(data, data + len);
    uint64_t bit_len = static_cast<uint64_t>(len) * 8ULL;
    msg.push_back(0x80);
    while ((msg.size() % 64) != 56) {
        msg.push_back(0x00);
    }
    for (int i = 7; i >= 0; --i) {
        msg.push_back(static_cast<uint8_t>((bit_len >> (i * 8)) & 0xFF));
    }

    for (size_t offset = 0; offset < msg.size(); offset += 64) {
        uint32_t w[64];
        for (int i = 0; i < 16; ++i) {
            size_t idx = offset + static_cast<size_t>(i) * 4;
            w[i] = (static_cast<uint32_t>(msg[idx]) << 24) |
                   (static_cast<uint32_t>(msg[idx + 1]) << 16) |
                   (static_cast<uint32_t>(msg[idx + 2]) << 8) |
                   static_cast<uint32_t>(msg[idx + 3]);
        }
        for (int i = 16; i < 64; ++i) {
            uint32_t s0 = rotr32(w[i - 15], 7) ^ rotr32(w[i - 15], 18) ^ (w[i - 15] >> 3);
            uint32_t s1 = rotr32(w[i - 2], 17) ^ rotr32(w[i - 2], 19) ^ (w[i - 2] >> 10);
            w[i] = w[i - 16] + s0 + w[i - 7] + s1;
        }

        uint32_t a = h[0], b = h[1], c = h[2], d = h[3];
        uint32_t e = h[4], f = h[5], g = h[6], hh = h[7];

        for (int i = 0; i < 64; ++i) {
            uint32_t S1 = rotr32(e, 6) ^ rotr32(e, 11) ^ rotr32(e, 25);
            uint32_t ch = (e & f) ^ ((~e) & g);
            uint32_t temp1 = hh + S1 + ch + SHA256_K[i] + w[i];
            uint32_t S0 = rotr32(a, 2) ^ rotr32(a, 13) ^ rotr32(a, 22);
            uint32_t maj = (a & b) ^ (a & c) ^ (b & c);
            uint32_t temp2 = S0 + maj;

            hh = g; g = f; f = e; e = d + temp1;
            d = c; c = b; b = a; a = temp1 + temp2;
        }

        h[0] += a; h[1] += b; h[2] += c; h[3] += d;
        h[4] += e; h[5] += f; h[6] += g; h[7] += hh;
    }

    std::array<uint8_t, 32> out{};
    for (int i = 0; i < 8; ++i) {
        out[i * 4 + 0] = static_cast<uint8_t>((h[i] >> 24) & 0xFF);
        out[i * 4 + 1] = static_cast<uint8_t>((h[i] >> 16) & 0xFF);
        out[i * 4 + 2] = static_cast<uint8_t>((h[i] >> 8) & 0xFF);
        out[i * 4 + 3] = static_cast<uint8_t>(h[i] & 0xFF);
    }
    return out;
}

std::vector<uint8_t> chacha20_xor(
    const std::array<uint8_t, 32>& key,
    const std::array<uint8_t, 12>& nonce,
    uint32_t counter,
    const uint8_t* input,
    size_t len
) {
    std::vector<uint8_t> output(len);
    uint32_t state[16];
    uint32_t working[16];
    uint8_t keystream[64];

    for (size_t offset = 0; offset < len; offset += 64) {
        state[0] = 0x61707865u;
        state[1] = 0x3320646eu;
        state[2] = 0x79622d32u;
        state[3] = 0x6b206574u;
        for (int i = 0; i < 8; ++i) {
            state[4 + i] = load_le32(key.data() + i * 4);
        }
        state[12] = counter++;
        state[13] = load_le32(nonce.data() + 0);
        state[14] = load_le32(nonce.data() + 4);
        state[15] = load_le32(nonce.data() + 8);

        std::memcpy(working, state, sizeof(state));
        for (int r = 0; r < 10; ++r) {
            chacha_quarter_round(working[0], working[4], working[8], working[12]);
            chacha_quarter_round(working[1], working[5], working[9], working[13]);
            chacha_quarter_round(working[2], working[6], working[10], working[14]);
            chacha_quarter_round(working[3], working[7], working[11], working[15]);
            chacha_quarter_round(working[0], working[5], working[10], working[15]);
            chacha_quarter_round(working[1], working[6], working[11], working[12]);
            chacha_quarter_round(working[2], working[7], working[8], working[13]);
            chacha_quarter_round(working[3], working[4], working[9], working[14]);
        }

        for (int i = 0; i < 16; ++i) {
            store_le32(keystream + i * 4, working[i] + state[i]);
        }

        size_t block_len = std::min<size_t>(64, len - offset);
        for (size_t i = 0; i < block_len; ++i) {
            output[offset + i] = input[offset + i] ^ keystream[i];
        }
    }

    return output;
}

bool validate_onion_v3(const std::string& host) {
    std::string lower = host;
    std::transform(lower.begin(), lower.end(), lower.begin(), [](unsigned char c) {
        return static_cast<char>(std::tolower(c));
    });

    const std::string suffix = ".onion";
    if (lower.size() <= suffix.size()) return false;
    if (lower.compare(lower.size() - suffix.size(), suffix.size(), suffix) != 0) return false;

    std::string addr = lower.substr(0, lower.size() - suffix.size());
    size_t dot_pos = addr.rfind('.');
    if (dot_pos != std::string::npos) {
        addr = addr.substr(dot_pos + 1);
    }

    // Tor v3 onion addresses are strictly 56 base32 chars encoding [32B pubkey | 2B checksum | 1B version=0x03].
    if (addr.size() != 56) return false;
    auto decoded = base32_decode(addr);
    if (decoded.size() != 35) return false;
    return decoded[34] == 0x03;
}

CircuitIdentity create_fresh_circuit(uint64_t epoch) {
    std::random_device rd;
    std::mt19937_64 gen(
        (static_cast<uint64_t>(rd()) << 32) ^
        static_cast<uint64_t>(std::chrono::steady_clock::now().time_since_epoch().count()) ^
        epoch
    );

    auto random_bytes = [&](size_t count) {
        std::vector<uint8_t> buf(count);
        for (size_t i = 0; i < count; ++i) {
            buf[i] = static_cast<uint8_t>(gen() & 0xFF);
        }
        return buf;
    };

    auto s1 = random_bytes(32);
    auto s2 = random_bytes(32);
    auto s3 = random_bytes(32);

    CircuitIdentity cid{};
    cid.circuit_id = static_cast<uint32_t>(0x80000000u | (gen() & 0x7FFFFFFFu));
    cid.hop1_key = sha256(s1.data(), s1.size());
    cid.hop2_key = sha256(s2.data(), s2.size());
    cid.hop3_key = sha256(s3.data(), s3.size());
    cid.guard_fingerprint = to_hex(cid.hop1_key.data(), 8);
    cid.middle_fingerprint = to_hex(cid.hop2_key.data(), 8);
    cid.exit_fingerprint = to_hex(cid.hop3_key.data(), 8);
    cid.rotation_epoch = epoch;
    return cid;
}

std::vector<uint8_t> wrap_onion_cell(
    uint32_t circuit_id,
    uint8_t command,
    const std::vector<uint8_t>& payload,
    const CircuitIdentity& circuit
) {
    std::vector<uint8_t> body(TOR_CELL_PAYLOAD_SIZE, 0x00);
    size_t copy_len = std::min(payload.size(), TOR_CELL_PAYLOAD_SIZE - 2);
    body[0] = static_cast<uint8_t>((copy_len >> 8) & 0xFF);
    body[1] = static_cast<uint8_t>(copy_len & 0xFF);
    if (copy_len > 0) {
        std::memcpy(body.data() + 2, payload.data(), copy_len);
    }

    std::array<uint8_t, 12> nonce{};
    nonce[0] = static_cast<uint8_t>((circuit_id >> 24) & 0xFF);
    nonce[1] = static_cast<uint8_t>((circuit_id >> 16) & 0xFF);
    nonce[2] = static_cast<uint8_t>((circuit_id >> 8) & 0xFF);
    nonce[3] = static_cast<uint8_t>(circuit_id & 0xFF);
    nonce[4] = command;

    auto layer3 = chacha20_xor(circuit.hop3_key, nonce, 3, body.data(), body.size());
    auto layer2 = chacha20_xor(circuit.hop2_key, nonce, 2, layer3.data(), layer3.size());
    auto layer1 = chacha20_xor(circuit.hop1_key, nonce, 1, layer2.data(), layer2.size());

    std::vector<uint8_t> cell(TOR_CELL_SIZE);
    cell[0] = static_cast<uint8_t>((circuit_id >> 24) & 0xFF);
    cell[1] = static_cast<uint8_t>((circuit_id >> 16) & 0xFF);
    cell[2] = static_cast<uint8_t>((circuit_id >> 8) & 0xFF);
    cell[3] = static_cast<uint8_t>(circuit_id & 0xFF);
    cell[4] = command;
    std::memcpy(cell.data() + 5, layer1.data(), TOR_CELL_PAYLOAD_SIZE);
    return cell;
}

std::vector<uint8_t> peel_onion_cell(
    const std::vector<uint8_t>& cell,
    const CircuitIdentity& circuit
) {
    if (cell.size() != TOR_CELL_SIZE) return {};
    uint32_t circuit_id = (static_cast<uint32_t>(cell[0]) << 24) |
                          (static_cast<uint32_t>(cell[1]) << 16) |
                          (static_cast<uint32_t>(cell[2]) << 8) |
                          static_cast<uint32_t>(cell[3]);
    uint8_t command = cell[4];

    std::array<uint8_t, 12> nonce{};
    nonce[0] = static_cast<uint8_t>((circuit_id >> 24) & 0xFF);
    nonce[1] = static_cast<uint8_t>((circuit_id >> 16) & 0xFF);
    nonce[2] = static_cast<uint8_t>((circuit_id >> 8) & 0xFF);
    nonce[3] = static_cast<uint8_t>(circuit_id & 0xFF);
    nonce[4] = command;

    auto peel1 = chacha20_xor(circuit.hop1_key, nonce, 1, cell.data() + 5, TOR_CELL_PAYLOAD_SIZE);
    auto peel2 = chacha20_xor(circuit.hop2_key, nonce, 2, peel1.data(), peel1.size());
    auto peel3 = chacha20_xor(circuit.hop3_key, nonce, 3, peel2.data(), peel2.size());

    uint16_t len = (static_cast<uint16_t>(peel3[0]) << 8) | static_cast<uint16_t>(peel3[1]);
    if (len > TOR_CELL_PAYLOAD_SIZE - 2) return {};
    return std::vector<uint8_t>(peel3.begin() + 2, peel3.begin() + 2 + len);
}

std::string to_hex(const uint8_t* data, size_t len) {
    static constexpr char HEX[] = "0123456789ABCDEF";
    std::string out;
    out.reserve(len * 2);
    for (size_t i = 0; i < len; ++i) {
        out.push_back(HEX[(data[i] >> 4) & 0x0F]);
        out.push_back(HEX[data[i] & 0x0F]);
    }
    return out;
}

} // namespace deeponion
