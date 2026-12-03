import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { afterRenderEffect, Component, effect, ElementRef, inject, signal, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { Client } from '@stomp/stompjs';
import { forkJoin, Subscription } from 'rxjs';
import type { MessageResponse } from '../api/models/message-response';
import type { TripResponse } from '../api/models/trip-response';
import { DiscussionsService } from '../api/services/discussions.service';
import { TrajetsService } from '../api/services/trajets.service';
import { AuthService } from '../core/auth.service';
import { departureLabel, driverLabel, readPositiveId, tripLabel } from '../core/trip-display';

@Component({
  imports: [DatePipe, FormsModule],
  templateUrl: './chat-thread.html',
  styleUrl: './chat-thread.css',
})
export class ChatThread {
  private readonly discussions = inject(DiscussionsService);
  private readonly trips = inject(TrajetsService);
  private readonly auth = inject(AuthService);
  private readonly params = toSignal(inject(ActivatedRoute).paramMap);
  private readonly history = viewChild<ElementRef<HTMLElement>>('history');
  private client?: Client;

  readonly me = this.auth.user;
  readonly tripLabel = tripLabel;
  readonly departureLabel = departureLabel;
  readonly driverLabel = driverLabel;
  readonly trip = signal<TripResponse | undefined>(undefined);
  readonly messages = signal<MessageResponse[]>([]);
  readonly loading = signal(true);
  readonly connected = signal(false);
  readonly error = signal('');
  readonly connectionError = signal('');
  draft = '';

  constructor() {
    afterRenderEffect(() => {
      const history = this.history()?.nativeElement;
      if (history && this.messages().length) history.scrollTop = history.scrollHeight;
    });
    effect(onCleanup => {
      const tripId = readPositiveId(this.params()?.get('tripId') ?? null);
      this.reset();
      if (tripId === undefined) {
        this.loading.set(false);
        this.error.set('Ce trajet est introuvable.');
        return;
      }

      const requests = new Subscription();
      onCleanup(() => {
        requests.unsubscribe();
        const client = this.client;
        this.client = undefined;
        if (client) void client.deactivate();
      });
      requests.add(forkJoin({
        history: this.discussions.listTripMessages({ tripId }),
        trip: this.trips.getTrip({ id: tripId }),
      }).subscribe({
        next: ({ history, trip }) => {
          this.messages.set(history);
          this.trip.set(trip);
          this.loading.set(false);
          this.connect(tripId, requests);
        },
        error: (error: HttpErrorResponse) => this.showLoadError(error),
      }));
    });
  }

  send(): void {
    const client = this.client;
    const tripId = this.trip()?.id;
    const content = this.draft.trim();
    if (!client?.connected || tripId == null || !content || content.length > 2000) return;
    client.publish({
      destination: '/app/chat/' + tripId,
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ content }),
    });
    this.draft = '';
  }

  private connect(tripId: number, requests: Subscription): void {
    const url = new URL('/ws', window.location.href);
    url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:';
    const client = new Client({
      brokerURL: url.href,
      connectionTimeout: 8000,
      reconnectDelay: 3000,
    });
    this.client = client;

    client.beforeConnect = () => {
      const token = this.auth.token();
      if (token) {
        client.connectHeaders = { Authorization: 'Bearer ' + token };
      } else {
        this.connectionError.set('Reconnectez-vous pour envoyer un message.');
        void client.deactivate();
      }
    };
    client.onConnect = () => {
      if (this.client !== client) return;
      client.subscribe('/topic/trips/' + tripId, frame => {
        if (this.client !== client) return;
        try {
          const message = JSON.parse(frame.body) as MessageResponse;
          if (message.tripId === tripId && typeof message.id === 'number') {
            this.mergeMessages([message]);
          }
        } catch {
          this.connectionError.set('Un message reçu est illisible.');
        }
      });
      this.connected.set(true);
      this.connectionError.set('');
      requests.add(this.discussions.listTripMessages({ tripId }).subscribe({
        next: messages => this.mergeMessages(messages),
        error: (error: HttpErrorResponse) => {
          if (error.status === 401 || error.status === 403 || error.status === 404) {
            this.showLoadError(error);
            void client.deactivate();
          }
        },
      }));
    };
    client.onWebSocketClose = () => {
      if (this.client === client) this.connected.set(false);
    };
    client.onStompError = frame => {
      if (this.client !== client) return;
      this.connected.set(false);
      this.connectionError.set(frame.headers['message'] || 'La discussion a été déconnectée.');
      void client.deactivate();
    };
    client.activate();
  }

  private mergeMessages(incoming: MessageResponse[]): void {
    this.messages.update(current => {
      const byId = new Map(current.map(message => [message.id, message]));
      for (const message of incoming) byId.set(message.id, message);
      return [...byId.values()].sort((a, b) =>
        Date.parse(a.sentAt ?? '') - Date.parse(b.sentAt ?? '') || (a.id ?? 0) - (b.id ?? 0),
      );
    });
  }

  private showLoadError(error: HttpErrorResponse): void {
    this.loading.set(false);
    this.trip.set(undefined);
    this.messages.set([]);
    if (error.status === 403) {
      this.error.set('Cette discussion est réservée au conducteur et aux passagers confirmés.');
    } else if (error.status === 404) {
      this.error.set('Ce trajet est introuvable.');
    } else {
      this.error.set('Impossible de charger cette discussion.');
    }
  }

  private reset(): void {
    this.trip.set(undefined);
    this.messages.set([]);
    this.loading.set(true);
    this.connected.set(false);
    this.error.set('');
    this.connectionError.set('');
    this.draft = '';
  }

  // ===== LIVE CODING : modèles à copier =====

  // Sans paramètre : GET qui renvoie un texte
  testSimple(): void {
    fetch('/api/trips/live/chat/test')
      .then(response => response.text())
      .then(text => alert(text));
  }

  // @PathVariable : la valeur est dans l'URL
  testPathVariable(): void {
    fetch('/api/trips/live/chat/echo/42')
      .then(response => response.text())
      .then(text => alert(text));
  }

  // @RequestBody : POST avec un corps JSON
  testBody(): void {
    fetch('/api/trips/live/chat/body', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ texte: 'hello' })
    })
      .then(response => response.text())
      .then(text => alert(text));
  }
}
