import { createHmac, randomUUID } from "node:crypto";
import { createRemoteJWKSet, jwtVerify } from "jose";

const PROJECT_ID = "buzdar-customer-service";
const ADMIN_UID = "xo2uu4HMFWSIeetnON02Pb2aopY2";
const FIREBASE_JWKS = createRemoteJWKSet(
  new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com")
);

type ApiRequest = {
  method?: string;
  headers: { authorization?: string | string[] };
};
type ApiResponse = {
  setHeader(name: string, value: string): void;
  status(code: number): ApiResponse;
  json(value: unknown): void;
};

export default async function handler(req: ApiRequest, res: ApiResponse) {
  res.setHeader("Cache-Control", "no-store, max-age=0");
  res.setHeader("Content-Type", "application/json; charset=utf-8");

  if (req.method !== "POST") {
    res.setHeader("Allow", "POST");
    return res.status(405).json({ error: "Method not allowed." });
  }

  const authorization = Array.isArray(req.headers.authorization)
    ? req.headers.authorization[0]
    : req.headers.authorization;
  const match = authorization?.match(/^Bearer\s+(.+)$/i);
  if (!match) return res.status(401).json({ error: "Admin sign-in required." });

  try {
    const { payload } = await jwtVerify(match[1], FIREBASE_JWKS, {
      issuer: `https://securetoken.google.com/${PROJECT_ID}`,
      audience: PROJECT_ID,
      subject: ADMIN_UID,
    });
    if (payload.user_id !== ADMIN_UID) {
      return res.status(403).json({ error: "Admin access denied." });
    }

    const privateKey = process.env.IMAGEKIT_PRIVATE_KEY;
    const publicKey = process.env.IMAGEKIT_PUBLIC_KEY;
    if (!privateKey || !publicKey) {
      return res.status(503).json({ error: "Image upload service is not configured yet." });
    }

    const token = randomUUID();
    const expire = Math.floor(Date.now() / 1000) + 30 * 60;
    const signature = createHmac("sha1", privateKey)
      .update(token + expire)
      .digest("hex");

    return res.status(200).json({ token, expire, signature, publicKey });
  } catch {
    return res.status(401).json({ error: "Admin authorization could not be verified." });
  }
}
