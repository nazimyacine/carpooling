import { HttpErrorResponse } from '@angular/common/http';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { Client } from '@stomp/stompjs';
import type { IMessage } from '@stomp/stompjs';
import { of, throwError } from 'rxjs';
import { DiscussionsService } from '../api/services/discussions.service';
import { ReservationsService } from '../api/services/reservations.service';
import { TrajetsService } from '../api/services/trajets.service';
import { AuthService } from '../core/auth.service';
import { ChatInbox } from './chat-inbox';
import { ChatThread } from './chat-thread';

describe('Discussions', () => {
  const trip = { id: 8, departureCity: { name: 'Paris' }, arrivalCity: { name: 'Lille' } };
  const firstMessage = { id: 1, tripId: 8, senderId: 4, content: 'Départ devant la gare.' };
  const route = { paramMap: of(convertToParamMap({ tripId: '8' })) };
  const listTripMessages = vi.fn();

  beforeEach(() => {
    listTripMessages.mockReset().mockReturnValue(of([firstMessage]));
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ActivatedRoute, useValue: route },
        { provide: AuthService, useValue: { user: signal({ id: 4 }), token: () => 'jwt' } },
        { provide: DiscussionsService, useValue: { listTripMessages } },
        { provide: TrajetsService, useValue: { getTrip: () => of(trip), listMyTrips: () => of([trip]) } },
        {
          provide: ReservationsService,
          useValue: {
            listMyBookings: () => of([
              { status: 'CONFIRMED', trip: { id: 9, departureCity: { name: 'Bordeaux' } } },
              { status: 'CANCELLED', trip: { id: 10, departureCity: { name: 'Marseille' } } },
            ]),
          },
        },
      ],
    });
  });

  afterEach(() => vi.restoreAllMocks());

  it('propose seulement les trajets conduits et les réservations confirmées', () => {
    const fixture = TestBed.createComponent(ChatInbox);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Paris');
    expect(fixture.nativeElement.textContent).toContain('Bordeaux');
    expect(fixture.nativeElement.textContent).not.toContain('Marseille');
  });

  it('charge l’historique, envoie le JWT au CONNECT et ajoute les messages en direct', async () => {
    let client: Client | undefined;
    let receive: ((message: IMessage) => void) | undefined;
    vi.spyOn(Client.prototype, 'activate').mockImplementation(function (this: Client) {
      client = this;
    });
    vi.spyOn(Client.prototype, 'deactivate').mockResolvedValue(undefined);
    const subscribe = vi.spyOn(Client.prototype, 'subscribe').mockImplementation((_destination, handler) => {
      receive = handler;
      return { id: 'chat', unsubscribe: () => undefined };
    });
    const fixture = TestBed.createComponent(ChatThread);
    fixture.detectChanges();

    expect(listTripMessages).toHaveBeenCalledWith({ tripId: 8 });
    expect(fixture.nativeElement.textContent).toContain(firstMessage.content);
    expect(client).toBeDefined();
    await client!.beforeConnect(client!);
    expect(client!.connectHeaders).toEqual({ Authorization: 'Bearer jwt' });
    client!.onConnect({ command: 'CONNECTED', headers: {}, body: '', binaryBody: new Uint8Array(), isBinaryBody: false });
    expect(subscribe).toHaveBeenCalledWith('/topic/trips/8', expect.any(Function));

    const live = { ...firstMessage, id: 2, content: 'À tout de suite !' };
    receive!({ body: JSON.stringify(live) } as IMessage);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain(live.content);
    expect(fixture.componentInstance.messages()).toEqual([firstMessage, live]);
  });

  it('garde la discussion fermée quand l’accès REST est refusé', () => {
    const activate = vi.spyOn(Client.prototype, 'activate');
    listTripMessages.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 403 })));
    const fixture = TestBed.createComponent(ChatThread);
    fixture.detectChanges();

    expect(activate).not.toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('textarea')).toBeNull();
    expect(fixture.nativeElement.textContent).toContain('réservée au conducteur');
  });
});
