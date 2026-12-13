export function AppVersion({ version = __APP_VERSION__ }: { version?: string }) {
  return <span className="app-version">{/^\d/.test(version) ? `v${version}` : version}</span>
}
