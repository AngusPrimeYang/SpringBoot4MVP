# Deploying the baseplate to Kubernetes (kind + Helm)

Personal deployment practice: the Spring Boot enterprise API baseplate,
containerized and deployed to a local [kind](https://kind.sigs.k8s.io/)
cluster with a Helm chart. This demonstrates deployment literacy —
manifests, probes, rolling updates, autoscaling, ingress — **not**
production cluster operations. See [Honest boundaries](#honest-boundaries).

## Architecture

```
curl localhost:8080 (Host: baseplate.local)
        │  kind extraPortMappings 8080 -> node 30080
        ▼
Traefik (Ingress controller, NodePort 30080)
        │  Ingress: baseplate.local -> Service
        ▼
Service baseplate-enterprise-api-baseplate (ClusterIP 80 -> 8080)
        │
        ├── Pod (replica 1) ─┐
        └── Pod (replica 2) ─┴─> PostgreSQL StatefulSet (1 replica, PVC)
              ▲
        HPA (CPU 70%, 2–4 replicas) · PDB (minAvailable 1)
        Probes: startup/liveness/readiness -> Actuator health groups
```

Everything app-side is one Helm release
(`deploy/helm/enterprise-api-baseplate/`): Deployment, Service, Ingress,
ConfigMap, Secret (example values only), ServiceAccount, HPA, PDB, and a
PostgreSQL StatefulSet with a PVC so both app replicas share one database.
Traefik and metrics-server are cluster add-ons installed separately
(they are platform, not app).

## ECS → Kubernetes mapping

Coming from ECS Fargate, the mental model transfers; what changes is that
the node layer AWS hid is now visible and yours to configure.

| ECS Fargate | Kubernetes here |
|---|---|
| Task definition (image, env, CPU/mem, logs) | Pod spec in the Deployment |
| ECS Service desired count + rolling deploy | Deployment / ReplicaSet |
| ALB listener + target group + health check | Ingress + Service + readiness probe |
| Task role | ServiceAccount (on EKS: IRSA / Pod Identity) |
| Secrets Manager / SSM | Secret / ConfigMap (Secret is base64, not encryption) |
| Service auto scaling | HPA (needs metrics-server) |
| CDK synth → CloudFormation | `helm template` → manifests; values ≈ CDK props |
| CloudWatch logs | `kubectl logs`; metrics-server / Prometheus |

## Run it

### Option 1: GitHub Actions (the verified path)

Pushing `feat/k8s-deploy` runs `.github/workflows/deploy-smoke.yml`:
tests → docker build → kind cluster → load image → Traefik +
metrics-server → helm lint/template → helm install → rollout →
curl health + 401 check through Ingress → `helm test`.

### Option 2: your own machine (Docker Desktop)

Requires Docker, kind, kubectl, Helm.

```bash
docker build -t baseplate:dev -f deploy/Dockerfile .
kind create cluster --name baseplate --config deploy/kind/kind-config.yaml
kind load docker-image baseplate:dev --name baseplate

helm repo add traefik https://traefik.github.io/charts
helm repo update
helm upgrade --install traefik traefik/traefik -n traefik --create-namespace \
  --set service.type=NodePort --set ports.web.nodePort=30080 --wait

helm repo add metrics-server https://kubernetes-sigs.github.io/metrics-server/
helm repo update
helm upgrade --install metrics-server metrics-server/metrics-server \
  -n kube-system --set 'args={--kubelet-insecure-tls}' --wait

helm upgrade --install baseplate deploy/helm/enterprise-api-baseplate \
  -n baseplate --create-namespace \
  -f deploy/helm/enterprise-api-baseplate/values-kind.yaml \
  --set image.tag=dev --wait

kubectl get pods,svc,ingress,hpa,pdb -n baseplate
curl -H 'Host: baseplate.local' http://localhost:8080/actuator/health
helm test baseplate -n baseplate

kind delete cluster --name baseplate   # tear down; nothing persists
```

Notes that bite first-timers:

- A locally built image is invisible to kind nodes until
  `kind load docker-image`; `imagePullPolicy: IfNotPresent` and a
  non-`latest` tag stop the kubelet from trying a registry.
- Port mappings are fixed when the kind cluster is created.
- `values.yaml` holds safe defaults, `values-kind.yaml` the kind
  overrides. A future EKS file would override image repository (ECR),
  ingress class/annotations (ALB), storage class and secret handling —
  templates unchanged.

## Failure drills (what to practise, and what each proves)

1. `kubectl delete pod -n baseplate <pod>` — ReplicaSet replaces it;
   readiness keeps it out of the Service until healthy. (Self-healing)
2. Deploy a bad image tag — pods go ImagePullBackOff, old replicas keep
   serving; `helm rollback baseplate 1 -n baseplate`. (Release history)
3. Break the Service selector — endpoints go empty, Ingress returns 502;
   `kubectl get endpoints` is the first check. (Service discovery)
4. Set memory limit too low — OOMKilled, exit code 137, vs
   CrashLoopBackOff for app errors. (Resource model)
5. Point readiness at a failing path — pod runs but receives no traffic.
   Liveness must not depend on the DB, or a DB outage restarts every pod.
6. `kubectl drain` a worker — PDB `minAvailable: 1` blocks evicting the
   last replica. (Voluntary disruption protection)

## kind vs production — the differences that matter

- All nodes are containers on one host/kernel: no real AZ or node
  failure, no meaningful HA or performance signal.
- Default CNI (kindnet) does **not** enforce NetworkPolicy, so this
  chart makes no NetworkPolicy claim.
- Storage is a hostPath provisioner; data dies with the cluster.
  Production would use a CSI driver or, for the database, a managed
  service (RDS) with `postgres.enabled=false`.
- No cloud load balancer; Traefik is exposed via NodePort + port mapping.
- Secrets in values are examples. Production: External Secrets / cloud
  secret manager, `secret.create=false`, `secret.existingSecret=...`.
- Schema is created by Hibernate `ddl-auto: update` for convenience;
  production would use Flyway/Liquibase migrations.

## Honest boundaries

This is a personal project demonstrating that the baseplate can be
containerized and deployed to Kubernetes with Helm — probes, HPA, PDB,
non-root securityContext, ingress, CI smoke test. It is not production
Kubernetes operations experience: no cluster upgrades, etcd backup,
CNI/IPAM design, multi-tenancy, or on-call. The resume wording stays
at "personal project: deployed to a local kind cluster with Helm".
