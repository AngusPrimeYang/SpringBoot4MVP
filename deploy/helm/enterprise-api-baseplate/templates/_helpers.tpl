{{/*
Expand the name of the chart.
*/}}
{{- define "enterprise-api-baseplate.name" -}}
{{- .Chart.Name | trunc 63 | trimSuffix "-" }}
{{- end }}

{{/*
Create a default fully qualified app name.
*/}}
{{- define "enterprise-api-baseplate.fullname" -}}
{{- if contains .Chart.Name .Release.Name }}
{{- .Release.Name | trunc 63 | trimSuffix "-" }}
{{- else }}
{{- printf "%s-%s" .Release.Name .Chart.Name | trunc 63 | trimSuffix "-" }}
{{- end }}
{{- end }}

{{/*
PostgreSQL StatefulSet / headless Service name.
*/}}
{{- define "enterprise-api-baseplate.postgres.fullname" -}}
{{- printf "%s-postgres" (include "enterprise-api-baseplate.fullname" .) | trunc 63 | trimSuffix "-" }}
{{- end }}

{{/*
Chart name and version as used by the chart label.
*/}}
{{- define "enterprise-api-baseplate.chart" -}}
{{- printf "%s-%s" .Chart.Name .Chart.Version | replace "+" "_" | trunc 63 | trimSuffix "-" }}
{{- end }}

{{/*
Common labels.
*/}}
{{- define "enterprise-api-baseplate.labels" -}}
helm.sh/chart: {{ include "enterprise-api-baseplate.chart" . }}
{{ include "enterprise-api-baseplate.selectorLabels" . }}
app.kubernetes.io/version: {{ .Chart.AppVersion | quote }}
app.kubernetes.io/managed-by: {{ .Release.Service }}
{{- end }}

{{/*
Selector labels. Immutable once a Deployment exists — design them once.
*/}}
{{- define "enterprise-api-baseplate.selectorLabels" -}}
app.kubernetes.io/name: {{ include "enterprise-api-baseplate.name" . }}
app.kubernetes.io/instance: {{ .Release.Name }}
{{- end }}

{{/*
PostgreSQL selector labels.
*/}}
{{- define "enterprise-api-baseplate.postgres.selectorLabels" -}}
app.kubernetes.io/name: {{ include "enterprise-api-baseplate.name" . }}-postgres
app.kubernetes.io/instance: {{ .Release.Name }}
{{- end }}

{{/*
ServiceAccount name.
*/}}
{{- define "enterprise-api-baseplate.serviceAccountName" -}}
{{- if .Values.serviceAccount.create }}
{{- default (include "enterprise-api-baseplate.fullname" .) .Values.serviceAccount.name }}
{{- else }}
{{- default "default" .Values.serviceAccount.name }}
{{- end }}
{{- end }}

{{/*
Secret name: chart-created Secret, or an externally managed one.
*/}}
{{- define "enterprise-api-baseplate.secretName" -}}
{{- if .Values.secret.existingSecret }}
{{- .Values.secret.existingSecret }}
{{- else }}
{{- include "enterprise-api-baseplate.fullname" . }}
{{- end }}
{{- end }}
