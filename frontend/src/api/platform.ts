import { request } from "./client";
import { routes } from "./routes";

export type InterviewStatus = "CREATED" | "CONFIRMED" | "CANCELLED" | "COMPLETED";
export type Interview = {
  id: number;
  applicationId: number;
  candidateEmail: string;
  recruiterEmail: string;
  startsAt: string;
  endsAt: string;
  meetingUrl: string | null;
  status: InterviewStatus;
  createdAt: string;
};
export type DocumentMetadata = {
  id: string;
  applicationId: number;
  fileName: string;
  contentType: string;
  sizeBytes: number;
  uploadedAt: string;
};
export type DownloadLink = { id: string; downloadUrl: string; expiresAt: string };

export const platformApi = {
  interviews: () => request<Interview[]>(routes.interviews),
  createInterview: (data: {
    applicationId: number;
    startsAt: string;
    endsAt: string;
    meetingUrl?: string;
  }) =>
    request<Interview>(routes.interviews, {
      method: "POST",
      body: JSON.stringify(data),
    }),
  updateInterviewStatus: (id: number, status: InterviewStatus) =>
    request<Interview>(`${routes.interview(id)}/status`, {
      method: "PUT",
      body: JSON.stringify({ status }),
    }),
  documents: (applicationId: number) =>
    request<DocumentMetadata[]>(`${routes.documents}?applicationId=${applicationId}`),
  uploadDocument: (applicationId: number, file: File) => {
    const body = new FormData();
    body.append("file", file);
    return request<DocumentMetadata>(`${routes.documents}?applicationId=${applicationId}`, {
      method: "POST",
      body,
    });
  },
  downloadLink: (id: string) =>
    request<DownloadLink>(`${routes.document(id)}/download-url`),
};
