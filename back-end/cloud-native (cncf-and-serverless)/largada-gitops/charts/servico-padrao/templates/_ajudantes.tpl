{{- define "usa-rollout" -}}
{{- if and (eq .Values.tipo "rollout") .Values.plataforma.rollouts }}sim{{ end }}
{{- end }}

{{- define "usa-keda" -}}
{{- if or .Values.preEscala .Values.escalaPorFila }}sim{{ end }}
{{- end }}

{{- define "escala-sozinho" -}}
{{- if or (include "usa-keda" .) (gt (int .Values.replicas.maximo) (int .Values.replicas.minimo)) }}sim{{ end }}
{{- end }}

{{/* What scales: the target of the HPA and of KEDA. */}}
{{- define "alvo" -}}
{{- if include "usa-rollout" . -}}
{ apiVersion: argoproj.io/v1alpha1, kind: Rollout, name: {{ .Values.nome }} }
{{- else -}}
{ apiVersion: apps/v1, kind: Deployment, name: {{ .Values.nome }} }
{{- end }}
{{- end }}

{{/* Up to double every 30 s, and down slowly, to avoid going up and down (section 12.2). */}}
{{- define "comportamento" -}}
scaleUp:
  stabilizationWindowSeconds: 0
  policies: [{ type: Percent, value: 100, periodSeconds: 30 }]
scaleDown:
  stabilizationWindowSeconds: 300
  policies: [{ type: Pods, value: 2, periodSeconds: 300 }]
{{- end }}
