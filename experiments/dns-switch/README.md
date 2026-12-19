# DNS Switch — minimal DNS-only VPN prototype

Package: `com.dnsswitch.app`

This is intentionally a DNS-only local `VpnService`: the TUN has only synthetic DNS host routes and no default IPv4/IPv6 routes. It does not provide an exit server, proxy, IP masking, firewall, ad blocker, or general traffic tunnel.

Features in this source:
- Multiple saved DNS profiles and multiple upstreams per profile.
- Cloudflare, Google and Quad9 examples.
- Custom DNS profile form.
- Last-selected profile persisted.
- App-open auto-connect after initial Android VPN consent.
- DNS upstream transports: UDP, TCP, DoH and DoT.
- UDP DNS packet handling over IPv4 and basic IPv6.

Important limitations before real-world use:
- The local TUN packet engine currently handles DNS over UDP only. It does not implement TCP SYN/ACK/sequence handling for DNS-over-TCP packets sent by apps.
- IPv6 extension headers and fragmented IP packets are not supported.
- UDP upstream currently uses DatagramSocket; Android VpnService.protect is not available on DatagramSocket through this implementation, so VPN-loop avoidance for UDP upstream needs a protected DatagramSocket implementation before use.
- DoH bootstrap resolution is pinned to the supplied bootstrap IP, but the OkHttp socket itself is not currently created through a VpnService-protected SocketFactory. DoH therefore needs protected socket-factory integration before relying on it.
- The UI connection indicator is optimistic and is not yet bound to actual service state.
- Auto-connect occurs on Activity launch after VPN consent; Android may stop/restrict the service under battery or background policies.
- No build or physical-device test has been run in this environment.

Do not treat this prototype as a leak-proof privacy product until these limitations are implemented and tested.
