# LM Pastel: direct-network hosting
The existing Railway deployment successfully authenticates and submits searches, but user testing reports zero peers while the Android client returns results for the same input. A missing inbound peer route is a plausible cause, not a proven exclusive cause. Railway's ingress and egress addressing are separate, so merely exposing one proxy port cannot establish the three direct peer routes required here.

Deploy this branch on a Linux host with Docker Compose and a public IPv4 address that is also the address used for outbound Soulseek connections. Use a provider that permits authorized peer-to-peer file transfers. Point a DNS hostname at the host. Allow inbound TCP 80, 443, 50300, 50301 and 50302 in the provider firewall. Do not expose 8080 or the daemon API ports 15030–15032. The three Soulseek ports must map to the identical public port numbers, without a second NAT translation. The API stays loopback-only inside the app container.

Set LM_DOMAIN in the environment to your actual hostname and run:
`docker compose -f compose.direct.yml up -d --build`

Caddy handles HTTPS. Visit the hostname in Safari and add it to the home screen. Existing application limits remain: three sessions, 150 MB per session, temporary server files, ordinary username/password sign-in, no extra code.

Acceptance tests: verify /health and valid HTTPS; verify the three public TCP ports against their corresponding active session listeners; sign in with a test account; search a known legally shareable file; confirm peers and file counts greater than zero; download a file authorized for sharing, save locally, verify playback; confirm a second session cannot access the first session's files. Run the same search on Android as a control. Do not mark the migration successful until these checks pass. No VPS has been provisioned by this change. Deployment can require paid hosting.
