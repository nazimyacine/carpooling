import { AfterViewInit, Component, ElementRef, OnChanges, OnDestroy, input, viewChild } from '@angular/core';
import { circleMarker, featureGroup, map, polyline, tileLayer } from 'leaflet';
import type { FeatureGroup, LatLngTuple, Map } from 'leaflet';
import type { CityResponse, TripResponse } from '../api/models';
import { tripLabel } from '../core/trip-display';

@Component({
  selector: 'app-trip-map',
  template: `
    <div #canvas class="map" role="region" aria-label="Carte des villes de départ et d’arrivée"></div>
    <p class="map-key"><span class="departure"></span> Départ <span class="arrival"></span> Arrivée</p>
  `,
  styles: `
    .map { min-height: 340px; border-radius: 12px; background: #e7eee8; }
    .map-key { display: flex; align-items: center; gap: .45rem; font-size: .85rem; margin-bottom: 0; }
    .map-key span { width: .65rem; height: .65rem; border-radius: 50%; display: inline-block; }
    .departure { background: #176953; }
    .arrival { background: #a05c16; margin-left: .6rem; }
  `
})
export class TripMap implements AfterViewInit, OnChanges, OnDestroy {
  readonly trips = input.required<readonly TripResponse[]>();
  private readonly canvas = viewChild.required<ElementRef<HTMLDivElement>>('canvas');
  private map?: Map;
  private routes?: FeatureGroup;

  ngAfterViewInit(): void {
    this.map = map(this.canvas().nativeElement, { scrollWheelZoom: false }).setView([46.6, 2.45], 5);
    tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">contributeurs OpenStreetMap</a>'
    }).addTo(this.map);
    this.routes = featureGroup().addTo(this.map);
    this.draw();
  }

  ngOnChanges(): void {
    this.draw();
  }

  ngOnDestroy(): void {
    this.map?.remove();
  }

  private draw(): void {
    const routes = this.routes;
    if (!routes || !this.map) return;
    routes.clearLayers();
    for (const trip of this.trips()) {
      const departure = this.point(trip.departureCity);
      const arrival = this.point(trip.arrivalCity);
      if (departure && arrival) {
        polyline([departure, arrival], { color: '#176953', dashArray: '5 7', weight: 2 }).addTo(routes);
      }
      if (departure) this.mark(routes, departure, '#176953', `Départ · ${tripLabel(trip)}`);
      if (arrival) this.mark(routes, arrival, '#a05c16', `Arrivée · ${tripLabel(trip)}`);
    }
    const bounds = routes.getBounds();
    if (bounds.isValid()) this.map.fitBounds(bounds, { padding: [24, 24], maxZoom: 10, animate: false });
  }

  private point(city?: CityResponse): LatLngTuple | undefined {
    if (typeof city?.latitude === 'number' && typeof city.longitude === 'number') {
      return [city.latitude, city.longitude];
    }
    return undefined;
  }

  private mark(routes: FeatureGroup, point: LatLngTuple, color: string, label: string): void {
    const tooltip = document.createElement('span');
    tooltip.textContent = label;
    circleMarker(point, { color: '#fff', weight: 2, radius: 7, fillColor: color, fillOpacity: 1 })
      .bindTooltip(tooltip)
      .addTo(routes);
  }
}
