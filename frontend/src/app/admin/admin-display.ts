import type { AdminReportPerson } from '../api/models';

const dateFormatter = new Intl.DateTimeFormat('fr-FR', {
  dateStyle: 'medium', timeStyle: 'short', timeZone: 'Europe/Paris'
});

export function dateLabel(value?: string): string {
  const time = Date.parse(value ?? '');
  return Number.isFinite(time) ? dateFormatter.format(time) : 'Date inconnue';
}

export function personLabel(person?: AdminReportPerson): string {
  if (!person) return 'Compte supprimé';
  const name = [person.firstName, person.lastName].filter(Boolean).join(' ') || 'Sans nom';
  return person.email ? `${name} (${person.email})` : name;
}
