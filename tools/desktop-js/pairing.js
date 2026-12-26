// Built locally. No CDN, remote key service or secure-context-only WebCrypto calls.
import {p256} from '@noble/curves/nist.js'
import {sha256} from '@noble/hashes/sha2.js'
import {hkdf} from '@noble/hashes/hkdf.js'
import {gcm} from '@noble/ciphers/aes.js'
const utf8 = s => new TextEncoder().encode(s)
const base64 = bytes => btoa(String.fromCharCode(...bytes))
export function pair(phone, pin) {
  const secret = p256.utils.randomPrivateKey()
  const pub = p256.getPublicKey(secret, false)
  const server = Uint8Array.from(atob(phone), c => c.charCodeAt(0))
  const shared = p256.getSharedSecret(secret, server, false).slice(1,33)
  secret.fill(0)
  const salt = sha256(new Uint8Array([...server, ...pub]))
  const keys = hkdf(sha256, shared, salt, utf8('Vault Desktop v1'), 48)
  shared.fill(0)
  const iv = crypto.getRandomValues(new Uint8Array(12))
  const sealed = gcm(keys.subarray(0,16), iv).encrypt(utf8(pin))
  const code = [...salt.slice(0,3)].map(n => n.toString(16).padStart(2,'0')).join('').toUpperCase()
  return {
    code, body: base64(pub) + '.' + base64(iv) + '.' + base64(sealed),
    open(bytes) {
      const data = gcm(keys.subarray(16,32), bytes.subarray(0,12)).decrypt(bytes.subarray(12))
      try { return JSON.parse(new TextDecoder().decode(data)) } finally { data.fill(0) }
    },
    draft(command) {
      const nonce = crypto.getRandomValues(new Uint8Array(12))
      const ciphertext = gcm(keys.subarray(32),nonce).encrypt(utf8(JSON.stringify(command)))
      return new Uint8Array([...nonce, ...ciphertext])
    },
    clear() { keys.fill(0) }
  }
}
