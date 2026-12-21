{{/* An Application of this repository or of an external chart.
     Arguments: raiz, nome, onda, ns, and either caminho (with optional parametros) or chart/repo/versao (with optional valores). */}}
{{- define "aplicacao" -}}
apiVersion: argoproj.io/v1alpha1
kind: Application
metadata:
  name: {{ .nome }}
  namespace: argocd
  annotations:
    argocd.argoproj.io/sync-wave: {{ .onda | quote }}
  finalizers: [resources-finalizer.argocd.argoproj.io]
spec:
  project: default
  {{- if .chart }}
  source:
    repoURL: {{ .repo }}
    chart: {{ .chart }}
    targetRevision: {{ .versao }}
    helm:
      releaseName: {{ .liberacao | default .nome }}
      {{- with .valores }}
      valuesObject:
        {{- toYaml . | nindent 8 }}
      {{- end }}
  {{- else }}
  source:
    repoURL: {{ .raiz.Values.repositorio }}
    targetRevision: main
    path: {{ .caminho }}
  {{- end }}
  destination:
    server: https://kubernetes.default.svc
    namespace: {{ .ns }}
  syncPolicy:
    automated: { prune: true, selfHeal: true }
    syncOptions: [CreateNamespace=false, ServerSideApply=true, RespectIgnoreDifferences=true, SkipDryRunOnMissingResource=true]
    retry: { limit: 20, backoff: { duration: 10s, factor: 2, maxDuration: 1m } }
  # The controllers write these fields in their own webhooks.
  ignoreDifferences:
    - group: admissionregistration.k8s.io
      kind: ValidatingWebhookConfiguration
      jqPathExpressions: ['.webhooks[]?.clientConfig.caBundle', '.webhooks[]?.failurePolicy', '.webhooks[]?.rules', '.webhooks[]?.namespaceSelector']
    - group: admissionregistration.k8s.io
      kind: MutatingWebhookConfiguration
      jqPathExpressions: ['.webhooks[]?.clientConfig.caBundle', '.webhooks[]?.rules', '.webhooks[]?.namespaceSelector']
{{- end }}
