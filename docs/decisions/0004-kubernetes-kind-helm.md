# ADR 0004: Deploy to kind with Helm (deployment practice, not production ops)

## Decision

The baseplate ships a `deploy/` directory: a multi-stage Dockerfile, a
kind cluster config, and a Helm chart (`deploy/helm/enterprise-api-baseplate/`)
that deploys 2 app replicas plus a PostgreSQL StatefulSet, with Actuator
probes, HPA, PDB, non-root securityContext and Traefik Ingress. CI
(`.github/workflows/deploy-smoke.yml`) creates the kind cluster, installs
the chart and smoke-tests through Ingress. Same repo as the app, on a
feature branch, so the deployment evidence sits next to the code it deploys.

## Why

- The portfolio gap was deployment literacy: ECS Fargate experience hides
  the node/network layer. kind runs upstream Kubernetes locally and in CI,
  so the skills practised (kubectl, probes, rollout, rollback, HPA) are
  the real API, not a simulator.
- Helm is both the packaging standard for third-party components
  (Traefik, metrics-server) and the parameterisation story: values files
  per environment, templates unchanged.
- PostgreSQL is included because 2 replicas on H2 in-memory would be a
  fake demonstration — each pod would hold its own data. A shared
  database makes replicas, HPA and rolling updates honest.

## Rejected

- **EKS first.** Paid control plane plus nodes/NAT/ALB, and it still
  would not be production operations experience. The chart is written so
  an EKS values file can be added later if target roles ask for it.
- **ingress-nginx.** Retired in March 2026 with no security fixes;
  Traefik (Ingress today, Gateway API path later) is maintained.
- **ArgoCD / Prometheus / NetworkPolicy in the MVP.** Scope creep toward
  platform engineering; also kind's default CNI does not enforce
  NetworkPolicy, so claiming it without Calico would be dishonest.
- **Separate repo for deploy.** Fragments the evidence chain
  (skill → MCP → API → deployment) across repositories.

## Boundaries

Personal project. This proves deployment to a local kind cluster with
Helm; it does not claim production cluster operations (upgrades, etcd,
CNI/IPAM, multi-tenancy, on-call). Example secret values only; schema via
Hibernate `ddl-auto` for convenience, not migrations.

## Revisit when

Target roles explicitly ask for EKS or GitOps/observability, or Phase 2
MCP needs its own deployable — then add an EKS values file or a second
chart, in that order.
