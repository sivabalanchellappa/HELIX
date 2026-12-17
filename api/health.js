// Lightweight Vercel health route. The mobile-hosted API has its own health route.
export default function handler(_req, res) {
  res.setHeader('Cache-Control', 'no-store');
  res.status(200).json({
    ok: true,
    service: 'hitler-ai-web-api',
    inference: 'phone-hosted',
    configured: Boolean(process.env.VITE_API_BASE_URL)
  });
}
