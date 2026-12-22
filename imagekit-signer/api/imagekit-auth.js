import { createHmac, randomUUID } from "node:crypto";
import { createRemoteJWKSet, jwtVerify } from "jose";

const PROJECT_ID = "buzdar-customer-service";
const ADMIN_UID = "xo2uu4HMFWSIeetnON02Pb2aopY2";
const jwks = createRemoteJWKSet(new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"));

export default async function handler(req, res) {
  res.setHeader("Cache-Control", "no-store");
  if (req.method !== "POST") {
    res.setHeader("Allow", "POST");
    return res.status(405).json({ error: "Method not allowed." });
  }
  const idToken = String(req.headers.authorization || "").match(/^Bearer\\s+(.+)$/i)?.[1];
  if (!idToken) return res.status(401).json({ error: "Admin sign-in required." });
  try {
    const { payload } = await jwtVerify(idToken, jwks, {
      issuer: `https://securetoken.google.com/${PROJECT_ID}`,
      audience: PROJECT_ID,
      subject: ADMIN_UID
    });
    if (payload.user_id !== ADMIN_UID) return res.status(403).json({ error: "Admin access denied." });
    const privateKey = process.env.IMAGEKIT_PRIVATE_KEY;
    const publicKey = process.env.IMAGEKIT_PUBLIC_KEY;
    if (!privateKey || !publicKey) return res.status(503).json({ error: "Image upload service is not configured yet." });
    const token = randomUUID();
    const expire = Math.floor(Date.now() / 1000) + 1800;
    const signature = createHmac("sha1", privateKey).update(token + expire).digest("hex");
    return res.status(200).json({ token, expire, signature, publicKey });
  } catch {
    return res.status(401).json({ error: "Admin authorization could not be verified." });
  }
}
